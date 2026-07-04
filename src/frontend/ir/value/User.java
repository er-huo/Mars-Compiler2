package frontend.ir.value;

import java.util.ArrayList;

public abstract class User extends Value{
    private ArrayList<Value> usees = new ArrayList<>();

    public User() {

    }

    public ArrayList<Value> getUsee() {
        return usees;
    }
}
