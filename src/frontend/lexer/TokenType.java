package frontend.lexer;

public enum TokenType {
    CONSTTK,
    INTTK,
    FLOATTK,
    VOIDTK,
    IFTK,
    ELSETK,
    WHILETK,
    BREAKTK,
    CONTINUETK,
    RETURNTK,
    INDENT,

    INTCONST,
    FLOATCONST,
    STRINGCONST,

    ASSIGN,
    PLUS,
    MINUS,
    MUL,
    DIV,
    MOD,
    EQ,
    NE,
    LT,
    GT,
    LE,
    GE,
    NOT,
    LAND,
    LOR,

    LPARENT,
    RPARENT,
    LBRACE,
    RBRACE,
    LBRACKET,
    RBRACKET,
    COMMA,
    SEMICN
}
