package frontend.parser;

import frontend.ast.CompUnit;
import frontend.ast.Node;
import frontend.lexer.TokenStream;

public class Parser {
    private CompUnit compUnit = new CompUnit();

    public Parser(TokenStream tokenStream) {
        Node.setTokenStream(tokenStream);
        compUnit.parse();
    }

    public CompUnit getCompUnit() {
        return compUnit;
    }
}
