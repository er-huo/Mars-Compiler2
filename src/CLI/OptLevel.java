package CLI;

public enum OptLevel {
    O0("Level-O0: lowest level"),
    O1("Level-O1: "),
    O2("Level-O2: ");

    private String info;

    OptLevel(String info) {
        this.info = info;
    }

    @Override
    public String toString() {
        return info;
    }

    public String info() {
        return info;
    }
}
