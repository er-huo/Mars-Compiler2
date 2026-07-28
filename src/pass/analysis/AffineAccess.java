package pass.analysis;

import midend.llvm.IrValue;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record AffineAccess(IrValue base, List<GepInst> chain, List<Term> terms) {

    /** 一维下标：{@code index} 每 +1，末端指针前进 {@code stride} 个元素。 */
    public record Term(IrValue index, long stride) {
    }

    /** 步长上限，防止畸形类型把乘积撑爆。 */
    private static final long MAX_STRIDE = 1L << 40;

    public static AffineAccess of(GepInst tail) {
        List<GepInst> chain = new ArrayList<>();
        IrValue base = tail;
        while (base instanceof GepInst gep) {
            if (gep.getIndex().size() != 1) {
                return null;            // GepSplit 之后不该出现，出现了就放弃
            }
            chain.add(gep);
            base = gep.getPointer();
        }
        Collections.reverse(chain);

        List<Term> terms = new ArrayList<>(chain.size());
        long stride = 1;
        for (int i = chain.size() - 1; i >= 0; i--) {
            GepInst gep = chain.get(i);
            terms.add(new Term(gep.getIndex().getFirst(), stride));
            if (!gep.hasLeadingZero()) {
                continue;               // 同类型偏移，退一级单位不变
            }
            if (!(pointeeOf(gep.getPointer().getType()) instanceof IrArrayType outer)) {
                return null;
            }
            stride *= outer.getLen();
            if (stride <= 0 || stride > MAX_STRIDE) {
                return null;
            }
        }
        Collections.reverse(terms);     // 与 chain 同序：从最外层维度到最内层
        return new AffineAccess(base, chain, terms);
    }

    /** 末端元素类型——所有 {@link Term#stride()} 都以它为单位。 */
    public IrType elementType() {
        return pointeeOf(chain.getLast().getType());
    }

    public long strideOf(IrValue index) {
        long total = 0;
        for (Term term : terms) {
            if (term.index() == index) {
                total += term.stride();
            }
        }
        return total;
    }

    private static IrType pointeeOf(IrType type) {
        return ((IrPointerType) type).getReferenceType();
    }
}