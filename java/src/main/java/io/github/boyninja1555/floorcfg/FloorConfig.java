package io.github.boyninja1555.floorcfg;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FloorConfig {
    public static final class Lexer {
        public static final class Token {
            public enum Type {
                Equals,
                OBlock,
                CBlock,
                OList,
                CList,
                Identifier,

                LiteralNull,
                LiteralString,
                LiteralNumber,
                LiteralBoolean,
            }

            public final @NotNull Type type;
            private final Object value;
            public final int row, col;

            public @NotNull String IdentifierValue() {
                if (this.type == Type.Identifier && this.value != null) return (String) this.value;
                return "";
            }

            public @NotNull String LiteralStringValue() {
                if (this.type == Type.LiteralString && this.value != null) return (String) this.value;
                return "";
            }

            public double LiteralNumberValue() {
                if (this.type == Type.LiteralNumber && this.value != null) return (double) this.value;
                return 0.0d;
            }

            public boolean LiteralBooleanValue() {
                if (this.type == Type.LiteralBoolean && this.value != null) return (boolean) this.value;
                return false;
            }

            public Token(@NotNull Type type, Object value, int row, int col) {
                this.type = type;
                this.value = value;
                this.row = row;
                this.col = col;
            }

            public Token(@NotNull Type type, int row, int col) {
                this.type = type;
                this.value = null;
                this.row = row;
                this.col = col;
            }

            public Token(double number, int row, int col) {
                this.type = Type.LiteralNumber;
                this.value = number;
                this.row = row;
                this.col = col;
            }

            public Token(boolean booleanValue, int row, int col) {
                this.type = Type.LiteralBoolean;
                this.value = booleanValue;
                this.row = row;
                this.col = col;
            }

            public Token(int row, int col) {
                this.type = Type.LiteralNull;
                this.value = null;
                this.row = row;
                this.col = col;
            }
        }

        private final List<Token> tokens;
        private final @NotNull StringBuilder error;
        private int row, col;

        private final String text;
        private final StringBuilder temp;
        private boolean inComment;
        private boolean inString;
        private boolean inEscape;

        public Token[] GetTokens() {
            return this.tokens.toArray(new Token[0]);
        }

        public @NotNull String GetError() {
            return error.toString();
        }

        public int GetRow() {
            return row;
        }

        public int GetCol() {
            return col;
        }

        public int[] GetRowCol() {
            return new int[]{row, col};
        }

        public Lexer(@NotNull String text) {
            this.tokens = new ArrayList<>();
            this.error = new StringBuilder();

            this.text = text;
            this.temp = new StringBuilder();
        }

        public boolean Tokenize() {
            this.tokens.clear();
            this.error.setLength(0);
            this.row = 1;
            this.col = 1;
            this.temp.setLength(0);
            this.inComment = false;
            this.inString = false;
            this.inEscape = false;

            for (char c : this.text.toCharArray()) {
                if (c == '\n') {
                    if (!FlushTemp())
                        return false;
                    if (this.inComment)
                        this.inComment = false;
                    this.col = 1;
                    this.row++;
                    continue;
                }

                if (this.inComment)
                    continue;

                if (this.inString) {
                    if (this.inEscape) {
                        if (c == 'n')
                            this.temp.append('\n');
                        else if (c == 'r')
                            this.temp.append('\r');
                        else if (c == 't')
                            this.temp.append('\t');
                        else if (c == 'b')
                            this.temp.append('\b');
                        else if (c == 'f')
                            this.temp.append('\f');
                        else if (c == '0')
                            this.temp.append('\0');
                        else if (c == '\\' || c == '"')
                            this.temp.append(c);
                        else {
                            this.error.append("unknown escape sequence");
                            return false;
                        }

                        this.inEscape = false;
                        continue;
                    }

                    if (c == '"') {
                        this.tokens.add(new Token(Token.Type.LiteralString, this.temp.toString(), this.row, this.col));
                        this.temp.setLength(0);
                        this.inString = false;
                        continue;
                    }

                    if (c == '\\') {
                        this.inEscape = true;
                        continue;
                    }

                    this.temp.append(c);
                    continue;
                }

                if (c == ' ' || c == '\t' || c == '\r') {
                    if (!FlushTemp())
                        return false;
                    continue;
                }

                if (c == '!') {
                    if (!FlushTemp())
                        return false;
                    this.inComment = true;
                    continue;
                }

                if (c == '=') {
                    if (!FlushTemp())
                        return false;
                    this.tokens.add(new Token(Token.Type.Equals, this.row, this.col));
                    continue;
                }

                if (c == '{') {
                    if (!FlushTemp())
                        return false;
                    this.tokens.add(new Token(Token.Type.OBlock, this.row, this.col));
                    continue;
                }

                if (c == '}') {
                    if (!FlushTemp())
                        return false;
                    this.tokens.add(new Token(Token.Type.CBlock, this.row, this.col));
                    continue;
                }

                if (c == '[') {
                    if (!FlushTemp())
                        return false;
                    this.tokens.add(new Token(Token.Type.OList, this.row, this.col));
                    continue;
                }

                if (c == ']') {
                    if (!FlushTemp())
                        return false;
                    this.tokens.add(new Token(Token.Type.CList, this.row, this.col));
                    continue;
                }

                if (c == '"') {
                    if (!FlushTemp())
                        return false;
                    this.inString = true;
                    continue;
                }

                this.temp.append(c);
            }

            return FlushTemp();
        }

        private boolean FlushTemp() {
            if (this.inString || this.inEscape) {
                this.error.append("strings cannot span multiple lines and must end at some point");
                return false;
            }

            if (this.temp.isEmpty())
                return true;

            var tempString = this.temp.toString();
            if (tempString.equals("null") || tempString.equals("nil") || tempString.equals("none"))
                this.tokens.add(new Token(row, col));
            else if (tempString.equals("true") || tempString.equals("false"))
                this.tokens.add(new Token(tempString.equals("true"), row, col));
            else {
                try {
                    double number = Double.parseDouble(tempString);
                    if (Double.isFinite(number))
                        this.tokens.add(new Token(number, row, col));
                    else
                        this.tokens.add(new Token(Token.Type.LiteralString, tempString, row, col));
                } catch (NumberFormatException ex) {
                    this.tokens.add(new Token(Token.Type.LiteralString, tempString, row, col));
                }
            }

            this.temp.setLength(0);
            return true;
        }
    }

    public static final char PATHSEP = ':';

    private final Map<String, FloorValue> entries;

    public FloorConfig() {
        this.entries = new HashMap<>();
    }

    public void Clear() {
        this.entries.clear();
    }

    public boolean Load(@NotNull String text, @NotNull PrintStream errors) {
        var lexer = new Lexer(text);
        if (!lexer.Tokenize()) {
            errors.println('(' + lexer.row + ':' + lexer.col + ") " + lexer.error);
            return false;
        }

        var path = new ArrayList<String>();
        var temp = new ArrayList<String>();
        var list = new ArrayList<FloorValue>();
        boolean inStatement = false;
        boolean inAssignment = false;
        boolean inList = false;
        for (var token : lexer.tokens) {
            if (inAssignment) {
                if (inList && token.type == Lexer.Token.Type.CList) {
                    this.entries.put(temp.getLast(), new FloorValue(list));
                    temp.removeLast();
                    list.clear();
                    inAssignment = false;
                    inList = false;
                    continue;
                }

                String key = "";
                if (!inList) {
                    var prefix = new StringBuilder(String.join(Character.toString(PATHSEP), path));
                    if (!path.isEmpty())
                        prefix.append(PATHSEP);
                    key = prefix.toString() + temp.getLast();
                    temp.removeLast();
                }

                if (token.type == Lexer.Token.Type.LiteralNull) {
                    var value = new FloorValue();
                    if (inList) list.add(value);
                    else {
                        this.entries.put(key, value);
                        inAssignment = false;
                    }

                    continue;
                }

                if (token.type == Lexer.Token.Type.LiteralString) {
                    var value = new FloorValue(token.LiteralStringValue());
                    if (inList) list.add(value);
                    else {
                        this.entries.put(key, value);
                        inAssignment = false;
                    }

                    continue;
                }

                if (token.type == Lexer.Token.Type.LiteralNumber) {
                    var value = new FloorValue(token.LiteralNumberValue());
                    if (inList) list.add(value);
                    else {
                        this.entries.put(key, value);
                        inAssignment = false;
                    }

                    continue;
                }

                if (token.type == Lexer.Token.Type.LiteralBoolean) {
                    var value = new FloorValue(token.LiteralBooleanValue());
                    if (inList) list.add(value);
                    else {
                        this.entries.put(key, value);
                        inAssignment = false;
                    }

                    continue;
                }

                if (token.type == Lexer.Token.Type.OList) {
                    temp.add(key);
                    inList = true;
                    continue;
                }

                errors.println('(' + token.row + ':' + token.col + ") assignments can only operate with null/nil/none, strings, numbers, booleans (true/false), and lists");
                return false;
            }

            if (inStatement) {
                inStatement = false;

                if (token.type == Lexer.Token.Type.Equals) {
                    inAssignment = true;
                    continue;
                }

                if (token.type == Lexer.Token.Type.OBlock) {
                    path.add(temp.getLast());
                    temp.removeLast();
                    continue;
                }

                errors.println('(' + token.row + ':' + token.col + ") identifiers can only be followed by a '=' (to assign a key's value) or a '{' (to deepen the hierarchy)");
                return false;
            }

            if (token.type == Lexer.Token.Type.CBlock) {
                if (path.isEmpty()) {
                    errors.println('(' + token.row + ':' + token.col + ") close-block statement without a matching open-block statement");
                    return false;
                }

                path.removeLast();
                continue;
            }

            if (token.type == Lexer.Token.Type.Identifier || token.type == Lexer.Token.Type.LiteralString) {
                temp.add(token.LiteralStringValue());
                inStatement = true;
                continue;
            }

            errors.println('(' + token.row + ':' + token.col + ") misplaced token");
            return false;
        }

        if (inStatement) {
            errors.println('(' + lexer.row + ':' + lexer.col + ") incomplete statement somewhere...?");
            return false;
        }

        if (inList) {
            errors.println('(' + lexer.row + ':' + lexer.col + ") incomplete list somewhere...?");
            return false;
        }

        if (inAssignment) {
            errors.println('(' + lexer.row + ':' + lexer.col + ") incomplete assignment somewhere...?");
            return false;
        }

        if (!path.isEmpty()) {
            errors.println('(' + lexer.row + ':' + lexer.col + ") missing " + path.size() + " close-block statements");
            return false;
        }

        return true;
    }

    public boolean LoadFile(@NotNull InputStream stream, @NotNull PrintStream errors) {
        String text;
        try {
            text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            errors.println(ex.getLocalizedMessage());
            return false;
        }

        return Load(text, errors);
    }

    public boolean KeyExists(@NotNull String path) {
        return entries.containsKey(path);
    }

    public boolean KeyIsOfType(@NotNull String path, FloorValue.Type type) {
        return KeyExists(path) && entries.get(path).type == type;
    }

    public String GetString(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.String)) return entries.get(path).StringValue();
        return "";
    }

    public double GetNumber(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.Number)) return entries.get(path).NumericalValue();
        return 0.0d;
    }

    public boolean GetBoolean(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.Boolean)) return entries.get(path).BooleanValue();
        return false;
    }

    public List<FloorValue> GetRawList(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.List)) return entries.get(path).ListValue();
        return new ArrayList<>();
    }

    public List<String> GetStringList(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.List)) {
            var list = entries.get(path).ListValue();
            var stringList = new ArrayList<String>();
            for (var item : list) {
                if (item.type != FloorValue.Type.String) return new ArrayList<>();
                stringList.add(item.StringValue());
            }

            return stringList;
        }

        return new ArrayList<>();
    }

    public List<Double> GetNumberList(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.List)) {
            var list = entries.get(path).ListValue();
            var numberList = new ArrayList<Double>();
            for (var item : list) {
                if (item.type != FloorValue.Type.Number) return new ArrayList<>();
                numberList.add(item.NumericalValue());
            }

            return numberList;
        }

        return new ArrayList<>();
    }

    public List<Boolean> GetBooleanList(@NotNull String path) {
        if (KeyIsOfType(path, FloorValue.Type.List)) {
            var list = entries.get(path).ListValue();
            var booleanList = new ArrayList<Boolean>();
            for (var item : list) {
                if (item.type != FloorValue.Type.Boolean) return new ArrayList<>();
                booleanList.add(item.BooleanValue());
            }

            return booleanList;
        }

        return new ArrayList<>();
    }
}
