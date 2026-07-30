package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrArrayType;
import pass.analysis.PurityAnalysis;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.List;

/**
 * 函数记忆化：给「纯 + 整型参数 + 递归」的函数加一张查找表，把重复子问题的指数级重算换成查表。
 *
 * <p>完整设计（命中判据、失效机制、表的形状、验收标准）见
 * {@code doc/plan/roadmap.md} §10，这里只记实现上最容易写错的几处。
 *
 * <h3>缓存什么时候失效——代次号</h3>
 * 函数是纯的，结果只取决于「实参 + 它读到的全局」。全局什么时候可能变？
 * <b>只在调用不纯函数的时刻</b>（库函数 {@code getarray} 就是这样往全局数组里写的）。
 * 于是设一个全局代次号 {@code __memo_gen}，在<b>每一处对不纯函数的调用之后</b> {@code +1}；
 * 表项记下自己是哪一代的，命中要求代次号相等。
 * <b>这条判据不涉及任何执行顺序推理</b>——不需要证明「写都发生在调用之前」。
 *
 * <h3>表的形状——定长直接映射 + 键校验</h3>
 * 不去推参数范围（{@code w} 的上界根本推不出来），用定长表 + 键校验，未命中就照常算，
 * <b>永远正确</b>。一个表项的四个字段<b>连续存放</b>（{@code gen, k0, k1, value}），
 * 一次探查只碰一到两条 cache line——分成四个数组会变成四次 miss。
 *
 * <h3>两个初值陷阱</h3>
 * 表是零初始化的，所以 {@code gen} 的初值必须取 <b>1</b>，让「槽为 0」天然表示空；
 * 取 0 的话空表会被判成命中第 0 代。
 */
public class FunctionMemoization extends TransformPass {

    /** 表项数，取 2 的幂以便用与运算取模。16384 项 × 16 字节 = 256 KB。 */
    private static final int SLOTS = 1 << 14;

    /** 一个表项占几个 i32：代次号 + 最多 2 个键 + 值。 */
    private static final int SLOT_WORDS = 4;

    /** 参数个数上限——键的位置就这么多。 */
    private static final int MAX_PARAMETERS = 2;

    /** 函数体太小时查表比重算还贵。 */
    private static final int MIN_BODY_SIZE = 12;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    private IrGlobalValue generation;

    public FunctionMemoization(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        PurityAnalysis purity = new PurityAnalysis(module);
        List<IrFunction> targets = new ArrayList<>();
        for (IrFunction function : module.getFunctions()) {
            if (isMemoizable(function, purity)) {
                targets.add(function);
            }
        }
        if (targets.isEmpty()) {
            return false;
        }

        generation = defineGlobal(1, 1);
        for (IrFunction function : targets) {
            memoize(function);
        }
        bumpGenerationAfterImpureCalls(purity);
        return true;
    }

    // ------------------------------------------------------------------ 判据

    private static boolean isMemoizable(IrFunction function, PurityAnalysis purity) {
        if (function.isLibrary() || function.getBlocks().isEmpty()
                || !purity.isPure(function) || !function.getType().isInt()) {
            return false;
        }
        ArrayList<IrArgument> parameters = function.getArguments();
        if (parameters.isEmpty() || parameters.size() > MAX_PARAMETERS) {
            return false;
        }
        for (IrArgument parameter : parameters) {
            if (!parameter.getType().isInt()) {
                return false;
            }
        }
        int size = 0;
        boolean recursive = false;
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                size++;
                if (instr instanceof AllocaInst) {
                    return false;           // 新建入口块会把 alloca 挪出入口块，后端有假设
                }
                if (instr instanceof CallInst call && call.getFunction() == function) {
                    recursive = true;
                }
            }
        }
        return recursive && size >= MIN_BODY_SIZE;
    }

    // ------------------------------------------------------------------ 改写

    private void memoize(IrFunction function) {
        ArrayList<IrArgument> parameters = function.getArguments();
        IrGlobalValue table = defineGlobal(SLOTS * SLOT_WORDS, 0);

        IrBlock body = function.getBlocks().getFirst();
        IrBlock probe = new IrBlock(NAMES.getBlockName());
        IrBlock hit = new IrBlock(NAMES.getBlockName());
        function.getBlocks().add(0, probe);
        function.getBlocks().add(1, hit);

        // probe: 算槽首地址，比对代次号与全部键
        IrValue slot = slotAddress(probe, table, parameters);
        IrValue currentGeneration = load(probe, address(probe, generation, 0));
        // 没有 i1 的 AND 指令，条件用链式分支：任一处不等就直接落回原入口重算。
        IrBlock stage = probe;
        IrValue check = compare(stage, load(stage, field(stage, slot, 0)), currentGeneration);
        for (int i = 0; i < parameters.size(); i++) {
            IrBlock next = new IrBlock(NAMES.getBlockName());
            function.getBlocks().add(function.getBlocks().indexOf(stage) + 1, next);
            stage.addInstr(new BrInst(check, next, body));
            stage = next;
            check = compare(stage, load(stage, field(stage, slot, 1 + i)), parameters.get(i));
        }
        stage.addInstr(new BrInst(check, hit, body));

        // hit: 直接把存好的值返回
        hit.addInstr(new RetInst(load(hit, field(hit, slot, SLOT_WORDS - 1))));

        // 每个 return 之前把结果写回表。注意键用的是**形参本身**，不是任何被改写过的东西。
        for (IrBlock block : new ArrayList<>(function.getBlocks())) {
            if (block == probe || block == hit) {
                continue;
            }
            if (block.getLast() instanceof RetInst ret && ret.getOperandCount() == 1) {
                IrValue result = ret.getOperand(0);
                block.removeInstr(ret);
                store(block, field(block, slot, 0), currentGeneration);
                for (int i = 0; i < parameters.size(); i++) {
                    store(block, field(block, slot, 1 + i), parameters.get(i));
                }
                store(block, field(block, slot, SLOT_WORDS - 1), result);
                block.addInstr(ret);
            }
        }
    }

    /** {@code (k0 * 31 + k1) & (SLOTS-1)} 再乘以表项宽度，得到槽首元素的下标。 */
    private IrValue slotAddress(IrBlock block, IrGlobalValue table,
                                ArrayList<IrArgument> parameters) {
        IrValue hash = parameters.getFirst();
        for (int i = 1; i < parameters.size(); i++) {
            hash = binary(block, BinaryOperator.OpType.MUL, hash, IrIntValue.of(31));
            hash = binary(block, BinaryOperator.OpType.ADD, hash, parameters.get(i));
        }
        // 没有 AND 指令，用两次取模把下标规整到 [0, SLOTS)——负实参也照样落在表内。
        // SLOTS 是 2 的幂，指令选择会把 srem 降成移位。
        hash = binary(block, BinaryOperator.OpType.SREM, hash, IrIntValue.of(SLOTS));
        hash = binary(block, BinaryOperator.OpType.ADD, hash, IrIntValue.of(SLOTS));
        hash = binary(block, BinaryOperator.OpType.SREM, hash, IrIntValue.of(SLOTS));
        hash = binary(block, BinaryOperator.OpType.MUL, hash, IrIntValue.of(SLOT_WORDS));
        return address(block, table, hash);
    }

    /** 槽内第 offset 个字段的地址。 */
    private static IrValue field(IrBlock block, IrValue slot, int offset) {
        if (offset == 0) {
            return slot;
        }
        ArrayList<IrValue> index = new ArrayList<>(1);
        index.add(IrIntValue.of(offset));
        GepInst gep = new GepInst(NAMES.getLocalName(), slot, index, false);
        insert(block, gep);
        return gep;
    }

    // -------------------------------------------------------------- 代次号

    /**
     * 在每一条对不纯函数的调用之后把代次号 +1。
     *
     * <p>只在<b>已经不纯</b>的函数里插入这条 store——调用了不纯函数的函数本身就不纯，
     * 所以不会把哪个纯函数弄脏，被记忆化的那些函数更不会。
     */
    private void bumpGenerationAfterImpureCalls(PurityAnalysis purity) {
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary()) {
                continue;
            }
            for (IrBlock block : function.getBlocks()) {
                for (IrInstruction instr : block.getInstructions()) {
                    if (!(instr instanceof CallInst call)
                            || purity.isPure(call.getFunction())) {
                        continue;
                    }
                    // 锚点必须先取出来。每插一条 `instr.getNext()` 就变成刚插的那条，
                    // 反复用它当锚点会把四条指令插成倒序，直接「用在定义之前」。
                    IrInstruction anchor = instr.getNext();
                    IrValue pointer = address(null, generation, 0);
                    block.insertBefore(anchor, (IrInstruction) pointer);
                    LoadInst old = new LoadInst(NAMES.getLocalName(), pointer);
                    block.insertBefore(anchor, old);
                    BinaryOperator next = new BinaryOperator(NAMES.getLocalName(),
                            IrTypeFactory.getIntType(), BinaryOperator.OpType.ADD,
                            old, IrIntValue.of(1));
                    block.insertBefore(anchor, next);
                    block.insertBefore(anchor, new StoreInst(pointer, next));
                }
            }
        }
    }

    // ------------------------------------------------------------ 小工具

    private IrGlobalValue defineGlobal(int words, int first) {
        IrArrayType type = IrTypeFactory.getArrayType(IrTypeFactory.getIntType(), words);
        IrArrayValue init = new IrArrayValue(type);
        if (first != 0) {
            init.addBasicValue(IrIntValue.of(first));
        }
        IrGlobalValue global = new IrGlobalValue(type, NAMES.getGlobalName(), init);
        module.addGlobalValue(global);
        return global;
    }

    /** 全局数组第 index 个元素的地址。{@code block} 为 null 时只造指令不插入。 */
    private static IrValue address(IrBlock block, IrGlobalValue global, Object index) {
        ArrayList<IrValue> indices = new ArrayList<>(1);
        indices.add(index instanceof IrValue value ? value : IrIntValue.of((Integer) index));
        GepInst gep = new GepInst(NAMES.getLocalName(), global, indices, true);
        if (block != null) {
            insert(block, gep);
        }
        return gep;
    }

    private static IrValue load(IrBlock block, IrValue pointer) {
        LoadInst load = new LoadInst(NAMES.getLocalName(), pointer);
        insert(block, load);
        return load;
    }

    private static void store(IrBlock block, IrValue pointer, IrValue value) {
        block.addInstr(new StoreInst(pointer, value));
    }

    private static IrValue compare(IrBlock block, IrValue lhs, IrValue rhs) {
        CmpInst cmp = new CmpInst(NAMES.getLocalName(), CmpInst.CmpType.ICMP,
                CmpInst.OpType.EQ, lhs, rhs);
        insert(block, cmp);
        return cmp;
    }

    private static IrValue binary(IrBlock block, BinaryOperator.OpType op,
                                  IrValue lhs, IrValue rhs) {
        BinaryOperator result = new BinaryOperator(NAMES.getLocalName(),
                IrTypeFactory.getIntType(), op, lhs, rhs);
        insert(block, result);
        return result;
    }

    private static void insert(IrBlock block, IrInstruction instr) {
        if (block.getLast() instanceof BrInst || block.getLast() instanceof JumpInst
                || block.getLast() instanceof RetInst) {
            block.insertBefore(block.getLast(), instr);
        } else {
            block.addInstr(instr);
        }
    }
}