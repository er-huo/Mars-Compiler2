package frontend.ast;

import frontend.lexer.Token;
import frontend.lexer.TokenStream;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public abstract class Node {
    private ArrayList<Node> components = new ArrayList<>();
    protected static TokenStream tokenStream;

    public static void setTokenStream(TokenStream tokenStream) {
        Node.tokenStream = tokenStream;
    }

    public abstract void parse();

    protected TokenType getCurType() {
        return tokenStream.curToken().getType();
    }

    public void addComponent(Node node) {
        node.parse();
        components.add(node);
    }
}
