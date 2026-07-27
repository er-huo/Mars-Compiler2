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
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局值编号：消除「算过一遍的表达式又算一遍」。
 *
 * <p>顺带做<b>块内</b> {@code load} 冗余消除：内存状态不随支配作用域继承，
 * 故这张表在每个块入口重置，且遇 {@code store}/{@code call} 整表清空。
 */
public class GlobalValueNumbering extends TransformPass {

    private final DominanceAnalysis dominanceAnalysis;

    private final Map<Object, IrInstruction> valueTable = new HashMap<>();

    private boolean changed;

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
            visit(function.getBlocks().getFirst(), dominanceAnalysis.getInfo(function));
        }
        return changed;
    }

    private void visit(IrBlock block, DominanceInfo dominance) {
        List<Object> scope = new ArrayList<>();
        Map<IrValue, LoadInst> availableLoads = new HashMap<>();

        for (IrInstruction instr : block.getInstructions()) {
            if (instr instanceof StoreInst || instr instanceof CallInst) {
                availableLoads.clear();
                continue;
            }
            if (instr instanceof LoadInst load) {
                LoadInst prior = availableLoads.get(load.getPointer());
                if (prior != null && prior.getType() == load.getType()) {
                    replace(load, prior);
                } else {
                    availableLoads.put(load.getPointer(), load);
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

    private void replace(IrInstruction instruction, IrInstruction prior) {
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

    private static Object operandKey(IrValue value) {
        return value instanceof IrConstant constant
                ? ConstantFolder.valueKey(constant)
                : new Identity(value);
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