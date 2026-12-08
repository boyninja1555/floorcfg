#include "floorcfg.hpp"
#include <ranges>
#include <charconv>

namespace FloorCfg
{
    Config::Config()
    {
    }

    Config::~Config()
    {
    }

    void Config::Clear()
    {
        entries.clear();
    }

    bool Config::Load(const std::string &text, std::ostream &errors)
    {
        Lexer lexer(text);
        if (!lexer.Tokenize())
        {
            errors << '(' << lexer.row << ':' << lexer.col << ") " << lexer.error << std::endl;
            return false;
        }

        std::vector<std::string> path;
        std::vector<std::string> temp;
        std::vector<FloorCfg::Value> list;
        bool in_statement = false;
        bool in_assignment = false;
        bool in_list = false;
        for (const LexerToken &token : lexer.tokens)
        {
            if (in_assignment)
            {
                if (in_list && token.type == LexerToken::Type::CList)
                {
                    entries.insert_or_assign(temp.back(), FloorCfg::Value{FloorCfg::Value::Type::List, std::vector(list)});
                    temp.pop_back();
                    list.clear();
                    in_assignment = false;
                    in_list = false;
                    continue;
                }

                std::string key;
                if (!in_list)
                {
                    std::string prefix = (path | std::views::join_with(FCFG_PATHSEP) | std::ranges::to<std::string>());
                    if (!path.empty())
                        prefix += FCFG_PATHSEP;
                    key = prefix + temp.back();
                    temp.pop_back();
                }

                if (token.type == LexerToken::Type::LiteralNull)
                {
                    FloorCfg::Value value{FloorCfg::Value::Type::Null, std::monostate()};
                    if (in_list)
                        list.push_back(value);
                    else
                    {
                        entries.insert_or_assign(key, value);
                        in_assignment = false;
                    }

                    continue;
                }

                if (token.type == LexerToken::Type::LiteralString)
                {
                    FloorCfg::Value value{FloorCfg::Value::Type::String, std::string(std::get<std::string>(token.value))};
                    if (in_list)
                        list.push_back(value);
                    else
                    {
                        entries.insert_or_assign(key, value);
                        in_assignment = false;
                    }

                    continue;
                }

                if (token.type == LexerToken::Type::LiteralNumber)
                {
                    FloorCfg::Value value{FloorCfg::Value::Type::Number, std::get<double>(token.value)};
                    if (in_list)
                        list.push_back(value);
                    else
                    {
                        entries.insert_or_assign(key, value);
                        in_assignment = false;
                    }

                    continue;
                }

                if (token.type == LexerToken::Type::LiteralBoolean)
                {
                    FloorCfg::Value value{FloorCfg::Value::Type::Boolean, std::get<bool>(token.value)};
                    if (in_list)
                        list.push_back(value);
                    else
                    {
                        entries.insert_or_assign(key, value);
                        in_assignment = false;
                    }

                    continue;
                }

                if (token.type == LexerToken::Type::OList)
                {
                    temp.push_back(key);
                    in_list = true;
                    continue;
                }

                errors << '(' << token.row << ':' << token.col << ") assignments can only operate with null/nil/none, strings, numbers, booleans (true/false), and lists" << std::endl;
                return false;
            }

            if (in_statement)
            {
                in_statement = false;

                if (token.type == LexerToken::Type::Equals)
                {
                    in_assignment = true;
                    continue;
                }

                if (token.type == LexerToken::Type::OBlock)
                {
                    path.push_back(std::string(temp.back()));
                    temp.pop_back();
                    continue;
                }

                errors << '(' << token.row << ':' << token.col << ") identifiers can only be followed by a '=' (to assign a key's value) or a '{' (to deepen the hierarchy)" << std::endl;
                return false;
            }

            if (token.type == LexerToken::Type::CBlock)
            {
                if (path.empty())
                {
                    errors << '(' << token.row << ':' << token.col << ") close-block statement without a matching open-block statement" << std::endl;
                    return false;
                }

                path.pop_back();
                continue;
            }

            if (token.type == LexerToken::Type::Identifier || token.type == LexerToken::Type::LiteralString)
            {
                temp.push_back(std::string(std::get<std::string>(token.value)));
                in_statement = true;
                continue;
            }

            errors << '(' << token.row << ':' << token.col << ") misplaced token" << std::endl;
            return false;
        }

        if (in_statement)
        {
            errors << '(' << lexer.row << ':' << lexer.col << ") incomplete statement somewhere...?" << std::endl;
            return false;
        }

        if (in_list)
        {
            errors << '(' << lexer.row << ':' << lexer.col << ") incomplete list somewhere...?" << std::endl;
            return false;
        }

        if (in_assignment)
        {
            errors << '(' << lexer.row << ':' << lexer.col << ") incomplete assignment somewhere...?" << std::endl;
            return false;
        }

        if (!path.empty())
        {
            errors << '(' << lexer.row << ':' << lexer.col << ") missing " << path.size() << " close-block statements" << std::endl;
            return false;
        }

        return true;
    }

    bool Config::LoadFile(std::ifstream &stream, std::ostream &errors)
    {
        if (!stream)
        {
            errors << "Invalid stream" << std::endl;
            return false;
        }

        stream.seekg(0, std::ios::end);

        auto size = stream.tellg();
        if (size <= 0)
        {
            errors << "Invalid stream (tellg(); returned zero or sub-zero value)" << std::endl;
            return false;
        }

        stream.seekg(0, std::ios::beg);

        std::string text;
        text.resize_and_overwrite(static_cast<std::size_t>(size), [&](char *buf, std::size_t buf_size)
                                  { stream.read(buf, static_cast<std::streamsize>(buf_size));
                                    return static_cast<std::size_t>(stream.gcount()); });
        return Load(text, errors);
    }

    bool Config::KeyExists(const std::string &path)
    {
        return entries.contains(path);
    }

    bool Config::KeyIsOfType(const std::string &path, FloorCfg::Value::Type type)
    {
        if (!KeyExists(path))
            return false;
        return entries.at(path).type == type;
    }

    std::string Config::GetString(const std::string &path)
    {
        if (!KeyExists(path) || !KeyIsOfType(path, FloorCfg::Value::Type::String))
            return std::string();
        return std::string(std::get<std::string>(entries.at(path).value));
    }

    double Config::GetNumber(const std::string &path)
    {
        if (!KeyExists(path) || !KeyIsOfType(path, FloorCfg::Value::Type::Number))
            return 0.0;
        return std::get<double>(entries.at(path).value);
    }

    bool Config::GetBoolean(const std::string &path)
    {
        if (!KeyExists(path) || !KeyIsOfType(path, FloorCfg::Value::Type::Boolean))
            return false;
        return std::get<bool>(entries.at(path).value);
    }

    std::vector<FloorCfg::Value> Config::GetRawList(const std::string &path)
    {
        if (!KeyExists(path) || !KeyIsOfType(path, FloorCfg::Value::Type::List))
            return std::vector<FloorCfg::Value>();
        return std::vector(std::get<std::vector<FloorCfg::Value>>(entries.at(path).value));
    }

    std::vector<std::string> Config::GetStringList(const std::string &path)
    {
        std::vector<FloorCfg::Value> raw = GetRawList(path);
        std::vector<std::string> list;
        for (FloorCfg::Value value : raw)
        {
            if (value.type != FloorCfg::Value::Type::String)
                return std::vector<std::string>();
            list.push_back(std::string(std::get<std::string>(value.value)));
        }

        return list;
    }

    std::vector<double> Config::GetNumberList(const std::string &path)
    {
        std::vector<FloorCfg::Value> raw = GetRawList(path);
        std::vector<double> list;
        for (FloorCfg::Value value : raw)
        {
            if (value.type != FloorCfg::Value::Type::Number)
                return std::vector<double>();
            list.push_back(std::get<double>(value.value));
        }

        return list;
    }

    std::vector<bool> Config::GetBooleanList(const std::string &path)
    {
        std::vector<FloorCfg::Value> raw = GetRawList(path);
        std::vector<bool> list;
        for (FloorCfg::Value value : raw)
        {
            if (value.type != FloorCfg::Value::Type::Boolean)
                return std::vector<bool>();
            list.push_back(std::get<bool>(value.value));
        }

        return list;
    }

    Lexer::Lexer(const std::string &text) : text(text)
    {
    }

    Lexer::~Lexer()
    {
    }

    bool Lexer::Tokenize()
    {
        tokens.clear();
        error.clear();
        row = 1, col = 1;
        temp.clear();
        in_comment = false;
        in_string = false;
        in_escape = false;

        for (char c : text)
        {
            if (c == '\n')
            {
                if (!FlushTemp())
                    return false;
                if (in_comment)
                    in_comment = false;
                col = 1;
                row++;
                continue;
            }

            if (in_comment)
                continue;

            if (in_string)
            {
                if (in_escape)
                {
                    if (c == 'n')
                        temp.push_back('\n');
                    else if (c == 'r')
                        temp.push_back('\r');
                    else if (c == 't')
                        temp.push_back('\t');
                    else if (c == 'b')
                        temp.push_back('\b');
                    else if (c == 'f')
                        temp.push_back('\f');
                    else if (c == '0')
                        temp.push_back('\0');
                    else if (c == '\\' || c == '"')
                        temp.push_back(c);
                    else
                    {
                        error = "unknown escape sequence";
                        return false;
                    }

                    in_escape = false;
                    continue;
                }

                if (c == '"')
                {
                    tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::LiteralString, std::string(temp), row, col});
                    temp.clear();
                    in_string = false;
                    continue;
                }

                if (c == '\\')
                {
                    in_escape = true;
                    continue;
                }

                temp.push_back(c);
                continue;
            }

            if (c == ' ' || c == '\t' || c == '\r')
            {
                if (!FlushTemp())
                    return false;
                continue;
            }

            if (c == '!')
            {
                if (!FlushTemp())
                    return false;
                in_comment = true;
                continue;
            }

            if (c == '=')
            {
                if (!FlushTemp())
                    return false;
                tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::Equals, std::monostate(), row, col});
                continue;
            }

            if (c == '{')
            {
                if (!FlushTemp())
                    return false;
                tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::OBlock, std::monostate(), row, col});
                continue;
            }

            if (c == '}')
            {
                if (!FlushTemp())
                    return false;
                tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::CBlock, std::monostate(), row, col});
                continue;
            }

            if (c == '[')
            {
                if (!FlushTemp())
                    return false;
                tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::OList, std::monostate(), row, col});
                continue;
            }

            if (c == ']')
            {
                if (!FlushTemp())
                    return false;
                tokens.push_back(FloorCfg::LexerToken{FloorCfg::LexerToken::Type::CList, std::monostate(), row, col});
                continue;
            }

            if (c == '"')
            {
                if (!FlushTemp())
                    return false;
                in_string = true;
                continue;
            }

            temp.push_back(c);
        }

        if (!FlushTemp())
            return false;
        return true;
    }

    bool Lexer::FlushTemp()
    {
        if (in_string || in_escape)
        {
            error.append("strings cannot span multiple lines and must end at some point");
            return false;
        }

        if (temp.empty())
            return true;

        if (temp == "null" || temp == "nil" || temp == "none")
            tokens.push_back(FloorCfg::LexerToken(FloorCfg::LexerToken::Type::LiteralNull, std::monostate(), row, col));
        else if (temp == "true" || temp == "false")
            tokens.push_back(FloorCfg::LexerToken(FloorCfg::LexerToken::Type::LiteralBoolean, temp == "true", row, col));
        else
        {
            double number;
            auto [dptr, dec] = std::from_chars(temp.data(), temp.data() + temp.size(), number);
            if (dec == std::errc{} && dptr == temp.data() + temp.size())
                tokens.push_back(FloorCfg::LexerToken(FloorCfg::LexerToken::Type::LiteralNumber, number, row, col));
            else
                tokens.push_back(FloorCfg::LexerToken(FloorCfg::LexerToken::Type::Identifier, std::string(temp), row, col));
        }

        temp.clear();
        return true;
    }
}
