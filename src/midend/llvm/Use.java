package midend.llvm;

public class Use {
    private IrValue value;
    private final User user;

    public Use(User user, IrValue value) {
        this.user = user;
        this.value = value;
    }

    public IrValue getValue() {
        return value;
    }

    public void setValue(IrValue value) {
        this.value = value;
    }

    public User getUser() {
        return user;
    }
}