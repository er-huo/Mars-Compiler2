package backend.riscv;

public enum FloatRegister {
    FT0("ft0"),
    FT1("ft1"),
    FT2("ft2"),
    FT3("ft3"),
    FT4("ft4"),
    FT5("ft5"),
    FT6("ft6"),
    FT7("ft7"),

    FS0("fs0"),
    FS1("fs1"),

    FA0("fa0"),
    FA1("fa1"),
    FA2("fa2"),
    FA3("fa3"),
    FA4("fa4"),
    FA5("fa5"),
    FA6("fa6"),
    FA7("fa7"),

    FS2("fs2"),
    FS3("fs3"),
    FS4("fs4"),
    FS5("fs5"),
    FS6("fs6"),
    FS7("fs7"),
    FS8("fs8"),
    FS9("fs9"),
    FS10("fs10"),
    FS11("fs11"),

    FT8("ft8"),
    FT9("ft9"),
    FT10("ft10"),
    FT11("ft11");

    private final String name;

    FloatRegister(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }
}