package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * i32 字面量。<b>按值单例</b>——同一个数值在整个模块里只有一个对象。
 *
 * <p><b>为什么必须单例</b>：IR 里到处用 {@code ==} 判断「两个值是不是同一个值」
 * （SSA 值本来就该按对象身份判等）。若常量不单例，{@code phi [0, %a], [0, %b]}
 * 的两个 0 是两个对象，一切按身份判等的地方都会静默失效：
 * {@code PhiSimplify} 漏消平凡 Phi、{@code GVN} 漏合并公共子表达式……
 * 这个坑在本项目里出现过两次，与其在每个使用点都记得「常量要按值比」，
 * 不如从根上让「同值即同对象」。
 *
 * <p>共享是安全的：常量<b>不可变</b>、不参与 {@code replaceAllUsesWith}、
 * 后端 {@code Translator.operand} 也是每次就地物化（不进 {@code valueReg} 缓存），
 * 因此不存在「一个常量寄存器被跨块复用」的支配性问题。
 */
public final class IrIntValue extends IrConstant {

    private static final Map<Integer, IrIntValue> CACHE = new HashMap<>();

    private final int value;

    private IrIntValue(int value) {
        super(IrTypeFactory.getIntType(), String.valueOf(value));
        this.value = value;
    }

    public static IrIntValue of(int value) {
        return CACHE.computeIfAbsent(value, IrIntValue::new);
    }

    public int getValue() {
        return value;
    }

    @Override
    public String toString() {
        return type + " " + value;
    }
}
