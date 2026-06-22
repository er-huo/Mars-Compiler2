from __future__ import annotations

TOKEN_TYPES = {
    "const": "CONSTTK",
    "int": "INTTK",
    "float": "FLOATTK",
    "void": "VOIDTK",
    "if": "IFTK",
    "else": "ELSETK",
    "while": "WHILETK",
    "break": "BREAKTK",
    "continue": "CONTINUETK",
    "return": "RETURNTK",
    "=": "ASSIGN",
    "+": "PLUS",
    "-": "MINUS",
    "*": "MUL",
    "/": "DIV",
    "%": "MOD",
    "==": "EQ",
    "!=": "NE",
    "<": "LT",
    ">": "GT",
    "<=": "LE",
    ">=": "GE",
    "!": "NOT",
    "&&": "LAND",
    "||": "LOR",
    "(": "LPAREN",
    ")": "RPAREN",
    "{": "LBRACE",
    "}": "RBRACE",
    "[": "LBRACKET",
    "]": "RBRACKET",
    ",": "COMMA",
    ";": "SEMICN",
}


def token_type_for(name: str) -> str:
    if name in TOKEN_TYPES:
        return TOKEN_TYPES[name]
    if "." in name:
        return "FLOATCONST"
    if name[0].isdigit():
        return "INTCONST"
    if name[0] == '"':
        return "STRINGCONST"
    return "INDENT"


class OracleLexer:
    def __init__(self, source: str) -> None:
        self._source = source
        self._index = 0
        self._line_id = 1
        self._tokens: list[str] = []

    def lex(self) -> str:
        while not self._is_end():
            ch = self._read()
            if ch.isspace():
                if ch == "\n":
                    self._line_id += 1
                continue

            name = ""
            if ch.isalpha() or ch == "_":
                name = ch
                while not self._is_end() and (self._peek().isalnum() or self._peek() == "_"):
                    name += self._read()
            elif ch.isdigit() or ch == ".":
                name = ch
                is_hex = ch == "0" and not self._is_end() and self._peek() in {"x", "X"}
                while not self._is_end() and (self._peek().isalnum() or self._peek() == "."):
                    ch = self._read()
                    name += ch
                    if ch in {"e", "E"} and not is_hex:
                        while not self._is_end() and self._peek() in {"+", "-"}:
                            name += self._read()
                    if ch in {"p", "P"} and is_hex:
                        while not self._is_end() and self._peek() in {"+", "-"}:
                            name += self._read()
            elif ch in {"=", ">", "<", "!"}:
                name = ch
                if not self._is_end() and self._peek() == "=":
                    name += self._read()
            elif ch in {"|", "&"}:
                name = ch
                if not self._is_end():
                    name += self._read()
            elif ch == '"':
                name = ch
                while not self._is_end():
                    ch = self._read()
                    name += ch
                    if ch == '"':
                        break
            elif ch == "/":
                if not self._is_end() and self._peek() == "/":
                    while not self._is_end():
                        ch = self._read()
                        if ch == "\n":
                            self._line_id += 1
                            break
                    continue
                if not self._is_end() and self._peek() == "*":
                    self._read()
                    while not self._is_end():
                        ch = self._read()
                        if ch == "\n":
                            self._line_id += 1
                        elif ch == "*" and not self._is_end() and self._peek() == "/":
                            self._read()
                            break
                    continue
                name = ch
            else:
                name = ch

            if name:
                self._tokens.append(f"{name} {token_type_for(name)} {self._line_id}")

        return "".join(f"{token}\n" for token in self._tokens)

    def _is_end(self) -> bool:
        return self._index >= len(self._source)

    def _peek(self) -> str:
        return self._source[self._index]

    def _read(self) -> str:
        ch = self._source[self._index]
        self._index += 1
        return ch


def lex_source(source: str) -> str:
    return OracleLexer(source).lex()
