package midend.llvm;


public class NameAllocator {
    private static final NameAllocator instance = new NameAllocator();

    private final String GLOBAL_PREFIX = "@g";
    private final String LOCAL_PREFIX = "%l";
    private final String FUNC_PREFIX = "@f";

    private int globalCnt = 0;
    private int localCnt = 0;

    private NameAllocator() {};

    public String getGlobalName() {
        return GLOBAL_PREFIX + globalCnt++;
    }

    public static NameAllocator getInstance() {
        return instance;
    }
}