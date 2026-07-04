package frontend.ir.value;

public class Use {
    private final User user;
    private final Value usee;

    public Use(User user, Value usee) {
        this.user = user;
        this.usee = usee;
    }


    public User getUser() {
        return user;
    }

    public Value getUsee() {
        return usee;
    }
}
