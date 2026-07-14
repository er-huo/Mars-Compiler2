package midend.llvm;


public class NameAllocator {
    private static final NameAllocator instance = new NameAllocator();

    private final String GLOBAL_PREFIX = "@g";
    private final String LOCAL_PREFIX = "%l";
    private final String FUNC_PREFIX = "@f";
    private final String BLOCK_PREFIX = "b";
    private final String STRING_PREFIX = "@str";

    private int globalCnt = 0;
    private int localCnt = 0;
    private int functionCnt = 0;
    private int blockCnt = 0;
    private int stringCnt = 0;

    private NameAllocator() {};

    public String getGlobalName() {
        return GLOBAL_PREFIX + globalCnt++;
    }

    public String getStringName() {
        return STRING_PREFIX + stringCnt++;
    }

    public String getLocalName() {
        return LOCAL_PREFIX + localCnt++;
    }

    public String getBlockName() {
        return BLOCK_PREFIX + blockCnt++;
    }

    public String getFuncName(String name) {
        if (name.equals("main")) {
            return "@" + name;
        }
        else {
            return FUNC_PREFIX + functionCnt++;
        }
    }

    public static NameAllocator getInstance() {
        return instance;
    }
}