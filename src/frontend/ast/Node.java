package frontend.ast;

import frontend.lexer.Token;
import frontend.lexer.TokenStream;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public abstract class Node {
    protected ArrayList<Node> components = new ArrayList<>();
    protected static TokenStream tokenStream;

    public static void setTokenStream(TokenStream tokenStream) {
        Node.tokenStream = tokenStream;
    }

    public abstract void parse();

    protected boolean curTokenMatch(TokenType type) {
        if (tokenStream.isEnd()) return false;
        return tokenStream.curToken().getType() == type;
    }

    public void addComponent(Node node) {
        node.parse();
        components.add(node);
    }

    public ArrayList<Node> getComponents() {
        return components;
    }

    public Node getComponent(int index) {
        return components.get(index);
    }

    public int size() {
        return components.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Node node: components) {
            sb.append(node);
        }
        sb.append('<');
        sb.append(getClass().getSimpleName());
        sb.append('>');
        sb.append('\n');
        return sb.toString();
    }
}
