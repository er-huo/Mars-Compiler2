import frontend.lexer.Lexer;
import frontend.lexer.TokenStream;

import java.io.IOException;
import java.nio.file.Path;

public class Compiler {
    public static void main(String[] args) throws IOException {
        Path path = Path.of("input.txt");
        Lexer lexer = new Lexer(path);
        TokenStream tokens = lexer.getTokenStream();
        System.out.print(tokens);
    }
}