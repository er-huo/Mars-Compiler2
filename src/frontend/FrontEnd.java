package frontend;

import CLI.CompileSession;
import CLI.End;
import frontend.ast.CompUnit;
import frontend.ir.Visitor;
import frontend.lexer.Lexer;
import frontend.lexer.TokenStream;
import frontend.parser.Parser;
import util.IO;

import java.io.IOException;

public class FrontEnd extends End {
    private Lexer lexer;
    private Parser parser;
    private Visitor visitor;

    public FrontEnd(CompileSession session) throws IOException {
        super(session);

    }

    @Override
    public void work() throws IOException {
        lexer = new Lexer(getSession().getSrcPath());
        TokenStream tokenStream = lexer.getTokenStream();
        parser = new Parser(tokenStream);
        CompUnit compUnit = parser.getCompUnit();
        visitor = new Visitor(compUnit);

        log(compUnit);
        dump(IO.Type.AST, compUnit);

    }


}
