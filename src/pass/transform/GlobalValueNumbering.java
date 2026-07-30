package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.type.IrType;
import pass.analysis.AliasAnalysis;
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.transform.algebra.Constants;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局值编号：消除「算过一遍的表达式又算一遍」。
 *
 */
public class GlobalValueNumbering extends TransformPass {

    private final DominanceAnalysis dominanceAnalysis;

    private final Map<Object, IrInstruction> valueTable = new HashMap<>();

    private boolean changed;

    /** 每个函数一份——逃逸判断的缓存是按函数的。 */
    private AliasAnalysis alias;

    public GlobalValueNumbering(IrModule module, DominanceAnalysis dominanceAnalysis) {
        super(module);
        this.dominanceAnalysis = dominanceAnalysis;
    }

    @Override
    public boolean transform() {
        changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            valueTable.clear();
            alias = new AliasAnalysis();
            visit(function.getBlocks().getFirst(), dominanceAnalysis.getInfo(function));
        }
        return changed;
    }

    private void visit(IrBlock block, DominanceInfo dominance) {
        List<Object> scope = new ArrayList<>();
        // 指针 → 该地址当前持有的值。来源有二：刚 load 出来的（值就是那条 load），
        // 或刚 store 进去的（值就是被存的那个）。后者即 store→load 转发。
        Map<IrValue, IrValue> memory = new HashMap<>();

        for (IrInstruction instr : block.getInstructions()) {
            if (instr instanceof StoreInst store) {
                // 只清可能与被写地址重叠的条目——不同的全局 / 不同的 alloca 互不影响。
                memory.keySet().removeIf(pointer
                        -> alias.mayAlias(pointer, store.getAddr()));
                memory.put(store.getAddr(), store.getValue());
                continue;
            }
            if (instr instanceof CallInst) {
                // 只清「外界看得见」的地址：没逃逸出本函数的 alloca 谁也改不了它。
                memory.keySet().removeIf(alias::mayBeModifiedByCall);
                continue;
            }
            if (instr instanceof LoadInst load) {
                if (alias.isReadOnly(load.getPointer())) {
                    // 只读内存：读到的值恒定，可以像纯计算一样跨块参与值编号。
                    Object loadKey = List.of("load", new Identity(load.getPointer()));
                    IrInstruction seen = valueTable.get(loadKey);
                    if (seen != null) {
                        replace(load, seen);
                    } else {
                        valueTable.put(loadKey, load);
                        scope.add(loadKey);
                    }
                    continue;
                }
                IrValue available = memory.get(load.getPointer());
                if (available != null && available.getType() == load.getType()) {
                    replace(load, available);
                } else {
                    memory.put(load.getPointer(), load);
                }
                continue;
            }
            Object key = valueKey(instr);
            if (key == null) {
                continue;
            }
            IrInstruction prior = valueTable.get(key);
            if (prior != null) {
                replace(instr, prior);
            } else {
                valueTable.put(key, instr);
                scope.add(key);
            }
        }

        for (IrBlock child : dominance.getChildren(block)) {
            visit(child, dominance);
        }
        for (Object key : scope) {
            valueTable.remove(key);
        }
    }

    private void replace(IrInstruction instruction, IrValue prior) {
        instruction.replaceAllUsesWith(prior);
        instruction.removeFromBlock();
        changed = true;
    }

    private Object valueKey(IrInstruction instruction) {
        if (instruction instanceof BinaryOperator binary) {
            if (binary.getOpType() == null) {
                return null;
            }
            Object lhs = operandKey(binary.getLhs());
            Object rhs = operandKey(binary.getRhs());
            if (isCommutative(binary.getOpType()) && orderOf(lhs) > orderOf(rhs)) {
                Object tmp = lhs;
                lhs = rhs;
                rhs = tmp;
            }
            return List.of("bin", binary.getOpType(), lhs, rhs);
        }
        if (instruction instanceof CmpInst cmp) {
            if (cmp.getOpType() == null) {
                return null;
            }

            return List.of("cmp", cmp.getCmpType(), cmp.getOpType(),
                    operandKey(cmp.getLhs()), operandKey(cmp.getRhs()));
        }
        if (instruction instanceof GepInst gep) {
            List<Object> key = new ArrayList<>();
            key.add("gep");
            key.add(gep.hasLeadingZero());
            key.add(operandKey(gep.getPointer()));
            for (IrValue index : gep.getIndex()) {
                key.add(operandKey(index));
            }
            return key;
        }
        if (instruction instanceof ZextInst zext) {
            return List.of("zext", typeKey(zext.getType()), operandKey(zext.getValue()));
        }
        if (instruction instanceof SitofpInst sitofp) {
            return List.of("sitofp", operandKey(sitofp.getValue()));
        }
        if (instruction instanceof FptosiInst fptosi) {
            return List.of("fptosi", operandKey(fptosi.getValue()));
        }
        return null;
    }

    /**
     * 操作数在哈希键里的表示：一律按<b>对象身份</b>。
     *
     * <p>常量不需要特殊处理——它们<b>按值单例</b>（见 {@code IrIntValue} 的类注释），
     * 同值即同对象，身份判等就是值判等。
     */
    private static Object operandKey(IrValue value) {
        return new Identity(value);
    }

    private record Identity(IrValue value) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Identity(IrValue that) && that == value;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(value);
        }
    }

    private static boolean isCommutative(BinaryOperator.OpType op) {
        return op == BinaryOperator.OpType.ADD || op == BinaryOperator.OpType.MUL
                || op == BinaryOperator.OpType.FADD || op == BinaryOperator.OpType.FMUL;
    }

    private static int orderOf(Object key) {
        return key instanceof Identity identity
                ? System.identityHashCode(identity.value()) : Integer.MIN_VALUE;
    }

    private static String typeKey(IrType type) {
        return type.toString();
    }
}