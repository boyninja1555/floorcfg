#pragma once

#include <string>
#include <vector>
#include <unordered_map>
#include <variant>
#include <fstream>

#define FCFG_PATHSEP ':'

namespace FloorCfg
{
    struct Value
    {
        enum Type
        {
            Null,
            String,
            Number,
            Boolean,
            List,
        } type;

        std::variant<std::monostate, std::string, double, bool, std::vector<FloorCfg::Value>> value;
    };

    class Config
    {
    public:
        Config();

        ~Config();

        void Clear();

        bool Load(const std::string &text, std::ostream &errors);

        bool LoadFile(std::ifstream &stream, std::ostream &errors);

        bool KeyExists(const std::string &path);

        bool KeyIsOfType(const std::string &path, FloorCfg::Value::Type type);

        std::string GetString(const std::string &path);

        double GetNumber(const std::string &path);

        bool GetBoolean(const std::string &path);

        std::vector<FloorCfg::Value> GetRawList(const std::string &path);

        std::vector<std::string> GetStringList(const std::string &path);

        std::vector<double> GetNumberList(const std::string &path);

        std::vector<bool> GetBooleanList(const std::string &path);

    private:
        std::unordered_map<std::string, FloorCfg::Value> entries;
    };

    struct LexerToken
    {
        enum Type
        {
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
        } type;

        std::variant<std::monostate, std::string, double, bool> value;
        unsigned int row, col;
    };

    class Lexer
    {
    public:
        std::vector<FloorCfg::LexerToken> tokens;
        std::string error;
        unsigned int row, col;

        Lexer(const std::string &text);

        ~Lexer();

        bool Tokenize();

    private:
        const std::string &text;
        std::string temp;
        bool in_comment;
        bool in_string;
        bool in_escape;

        bool FlushTemp();
    };
}
