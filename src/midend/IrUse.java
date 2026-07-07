package midend;

import midend.llvm.IrValue;

public class IrUse {
    private final IrUser user;
    private final IrValue usee;

    public IrUse(IrUser user, IrValue usee) {
        this.user = user;
        this.usee = usee;
    }


    public IrUser getUser() {
        return user;
    }

    public IrValue getUsee() {
        return usee;
    }

}
