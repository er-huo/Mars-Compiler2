package pass.rslt;

import pass.Result;

public class TextResult extends Result {
    private String text;

    public TextResult(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }
}
