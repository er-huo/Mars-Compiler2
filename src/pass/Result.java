package pass;

public class Result {
    private boolean valid = true;

    public void invalid() {
        this.valid = false;
    }

    public boolean isValid() {
        return valid;
    }
}
