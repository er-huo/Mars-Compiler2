package frontend.lexer;

import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Objects;

public class Lexer {
    private final PushbackReader reader;
    private final TokenStream tokens = new TokenStream();
    private final HashMap<String, TokenType> hashMap = new HashMap<>();
    private int lineId = 1;

    public Lexer(Path path) throws IOException {
        reader = new PushbackReader(
                Files.newBufferedReader(path, StandardCharsets.UTF_8));
        mapInit();
        work();
    }

    public TokenStream getTokenStream() {
        return tokens;
    }

    public void work() throws IOException {
        while (!isEnd()) {
            char ch = (char) reader.read();
            if (Character.isWhitespace(ch)) {
                if (ch == '\n') {
                    lineId++;
                }
                continue;
            }

            StringBuilder name = new StringBuilder();
            if (Character.isLetter(ch) || ch == '_') {
                name.append(ch);
                while (!isEnd() && (Character.isLetterOrDigit(peek()) || peek() == '_')) {
                    name.append((char) reader.read());
                }
            }
            else if (Character.isDigit(ch) || ch == '.') {
                name.append(ch);
                boolean isHex = ch == '0' && !isEnd() && (peek() == 'x' || peek() == 'X');
                while (!isEnd() && (Character.isLetterOrDigit(peek()) || peek() == '.')) {
                    ch = (char) reader.read();
                    name.append(ch);
                    if ((ch == 'e' || ch == 'E') && !isHex) {
                        while (peek() == '+' || peek() == '-') {
                            name.append((char) reader.read());
                        }
                    }
                    if ((ch == 'p' || ch == 'P') && isHex) {
                        while (peek() == '+' || peek() == '-') {
                            name.append((char) reader.read());
                        }
                    }
                }
            }
            else if (ch == '=' || ch == '>' || ch == '<' || ch == '!') {
                name.append(ch);
                if (!isEnd() && peek() == '=') {
                    name.append((char) reader.read());
                }
            }
            else if (ch == '|' || ch == '&') {
                name.append(ch);
                name.append((char) reader.read());
            }
            else if (ch == '"') {
                name.append(ch);
                do {
                    ch = (char) reader.read();
                    name.append(ch);
                } while (ch != '"');
            }
            else if (ch == '/') {
                if (peek() == '/') {
                    while (!isEnd()) {
                        ch = (char) reader.read();
                        if (ch == '\n') {
                            lineId++;
                            break;
                        }
                    }
                }
                else if (peek() == '*') {
                    ch = (char) reader.read();
                    while (!isEnd()) {
                        ch = (char) reader.read();
                        if (ch == '\n') {
                            lineId++;
                        }
                        else if (ch == '*') {
                            if (peek() == '/') {
                                ch = (char) reader.read();
                                break;
                            }
                        }
                    }
                }
                else {
                    name.append(ch);
                }
            }
            else {
                name.append(ch);
            }
            name2token(name.toString());
        }
    }

    public void mapInit() {
        hashMap.put("const", TokenType.CONSTTK);
        hashMap.put("int", TokenType.INTTK);
        hashMap.put("float", TokenType.FLOATTK);
        hashMap.put("void", TokenType.VOIDTK);
        hashMap.put("if", TokenType.IFTK);
        hashMap.put("else", TokenType.ELSETK);
        hashMap.put("while", TokenType.WHILETK);
        hashMap.put("break", TokenType.BREAKTK);
        hashMap.put("continue", TokenType.CONTINUETK);
        hashMap.put("return", TokenType.RETURNTK);

        hashMap.put("=", TokenType.ASSIGN);
        hashMap.put("+", TokenType.PLUS);
        hashMap.put("-", TokenType.MINUS);
        hashMap.put("*", TokenType.MUL);
        hashMap.put("/", TokenType.DIV);
        hashMap.put("%", TokenType.MOD);

        hashMap.put("==", TokenType.EQ);
        hashMap.put("!=", TokenType.NE);
        hashMap.put("<", TokenType.LT);
        hashMap.put(">", TokenType.GT);
        hashMap.put("<=", TokenType.LE);
        hashMap.put(">=", TokenType.GE);

        hashMap.put("!", TokenType.NOT);
        hashMap.put("&&", TokenType.LAND);
        hashMap.put("||", TokenType.LOR);

        hashMap.put("(", TokenType.LPARENT);
        hashMap.put(")", TokenType.RPARENT);
        hashMap.put("{", TokenType.LBRACE);
        hashMap.put("}", TokenType.RBRACE);
        hashMap.put("[", TokenType.LBRACKET);
        hashMap.put("]", TokenType.RBRACKET);
        hashMap.put(",", TokenType.COMMA);
        hashMap.put(";", TokenType.SEMICN);
    }

    public boolean isEnd() throws IOException {
        int ch = reader.read();
        if (ch == -1) {
            return true;
        }
        else {
            reader.unread(ch);
            return false;
        }
    }

    public char peek() throws IOException {
        int ch = reader.read();
        reader.unread(ch);
        return (char) ch;
    }

    public void name2token(String name) {
        if (Objects.equals(name, "")) return;
        if (hashMap.containsKey(name)) {
            Token token = new Token(name, hashMap.get(name), lineId);
            tokens.addToken(token);
        }
        else if (name.charAt(0) == '"') {
            Token token = new Token(name, TokenType.STRINGCONST, lineId);
            tokens.addToken(token);
        }
        else if (Character.isDigit(name.charAt(0)) || name.charAt(0) == '.') {
            TokenType type = isFloat(name) ? TokenType.FLOATCONST : TokenType.INTCONST;
            Token token = new Token(name, type, lineId);
            tokens.addToken(token);
        }
        else {
            Token token = new Token(name, TokenType.IDENT, lineId);
            tokens.addToken(token);
        }
    }

    public boolean isFloat(String name) {
        return name.contains(".") ||
                !isHex(name) && (name.contains("e") || name.contains("E")) ||
                isHex(name) && (name.contains("p") || name.contains("P"));
    }

    public boolean isHex(String name) {
        return name.startsWith("0x") || name.startsWith("0X");
    }
}
