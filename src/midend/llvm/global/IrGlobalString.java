package midend.llvm.global;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrArrayType;

public class IrGlobalString extends IrValue {
    private String originString;
    private String string;
    private int length;

    public IrGlobalString(String name, String str) {
        super(IrTypeFactory.getVoidType(), name);
        this.originString = str.substring(1, str.length() - 1);
        initString();
        setType(computeType());
    }

    public String getString() {
        return string;
    }

    public String getOriginString() {
        return originString;
    }

    public int getLength() {
        return length;
    }

    private void initString() {
        StringBuilder sb = new StringBuilder();
        int count = 0;

        for (int i = 0; i < originString.length(); i++) {
            char c = originString.charAt(i);
            if (c == '\\' && i + 1 < originString.length()) {
                char next = originString.charAt(i + 1);
                i++;
                switch (next) {
                    case 'n' -> append(sb, '\n');
                    case 'r' -> append(sb, '\r');
                    case 't' -> append(sb, '\t');
                    case 'b' -> append(sb, '\b');
                    case 'f' -> append(sb, '\f');
                    case '0' -> append(sb, '\0');
                    case '\\' -> append(sb, '\\');
                    case '"' -> append(sb, '"');
                    default -> append(sb, next);
                }
            }
            else {
                append(sb, c);
            }
            count++;
        }
        append(sb, '\0');
        count++;

        this.string = sb.toString();
        this.length = count;
    }

    private static void append(StringBuilder sb, char c) {
        if (c >= 32 && c <= 126 && c != '"' && c != '\\') {
            sb.append(c);
        }
        else {
            sb.append(String.format("\\%02X", (int) c & 0xFF));
        }
    }

    private IrType computeType() {
        IrArrayType irArrayType = IrTypeFactory.getArrayType(IrTypeFactory.getByteType(), length);
        return IrTypeFactory.getPointerType(irArrayType);
    }

    private IrType getArrayType() {
        return IrTypeFactory.getArrayType(IrTypeFactory.getByteType(), length);
    }

    @Override
    public String toString() {
        return name + " = private unnamed_addr constant " + getArrayType() + " c\"" + string + "\"";
    }
}