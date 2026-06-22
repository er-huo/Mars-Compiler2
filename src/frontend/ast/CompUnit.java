package frontend.ast;

import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.value.Decl;
import frontend.lexer.TokenType;

public class CompUnit extends Node {

    @Override
    public void parse() {
        while (!tokenStream.isEnd()) {
            if (tokenStream.peek(2).getType() == TokenType.LPARENT) {
                addComponent(new Decl());
            }
            else {
                addComponent(new FuncDef());
            }
        }
    }
}
