package backend.riscv.frame;

import backend.riscv.FrameObject;
import midend.llvm.IrValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StackFrame {

    private final List<FrameObject> objects = new ArrayList<>();
    private final Map<IrValue, FrameObject> valueObjects = new HashMap<>();

    private int frameSize = -1;
    private int outgoingArgBytes = 0;

    public FrameObject allocate(IrValue value, FrameObject.Kind kind, int bytes) {
        FrameObject object = valueObjects.get(value);
        if (object != null) {
            return object;
        }
        object = create(kind, bytes);
        valueObjects.put(value, object);
        return object;
    }

    /** 登记一个匿名帧对象（溢出槽、保存槽等）。 */
    public FrameObject create(FrameObject.Kind kind, int bytes) {
        FrameObject object = new FrameObject(kind, bytes, alignOf(bytes));
        objects.add(object);
        return object;
    }

    /** 登记一个传入栈参数对象（位于调用者帧内）。 */
    public FrameObject createIncomingArg(IrValue value, int index) {
        FrameObject object = new FrameObject(FrameObject.Kind.INCOMING_ARG, 8, 8, index);
        objects.add(object);
        valueObjects.put(value, object);
        return object;
    }

    public FrameObject getObject(IrValue value) {
        return valueObjects.get(value);
    }

    public List<FrameObject> getObjects() {
        return objects;
    }

    /** 传出参数区大小（字节），由调用点的最大栈参数数量决定。 */
    public void reserveOutgoingArgs(int bytes) {
        outgoingArgBytes = Math.max(outgoingArgBytes, bytes);
    }

    public int getOutgoingArgBytes() {
        return outgoingArgBytes;
    }

    /** FrameLowering 指派完成后的 16 字节对齐帧大小。 */
    public int getFrameSize() {
        if (frameSize < 0) {
            throw new IllegalStateException("frame size not finalized yet");
        }
        return frameSize;
    }

    public boolean isFinalized() {
        return frameSize >= 0;
    }

    public void setFrameSize(int frameSize) {
        this.frameSize = frameSize;
    }

    private static int alignOf(int bytes) {
        return bytes >= 8 ? 8 : 4;
    }

    public static int alignTo(int value, int align) {
        return (value + align - 1) / align * align;
    }
}