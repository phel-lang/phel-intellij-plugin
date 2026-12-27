package org.phellang.language;

import com.intellij.lexer.FlexLexer;
import com.intellij.psi.tree.IElementType;
import org.phellang.language.psi.PhelTypes;

import static com.intellij.psi.TokenType.BAD_CHARACTER;
import static com.intellij.psi.TokenType.WHITE_SPACE;

%%

%public
%class PhelLexer
%implements FlexLexer
%function advance
%type IElementType
%unicode

%state REGEX_LITERAL

WHITE_SPACE=[\s,]+
LINE_COMMENT=(";" | "#!") .*
STR_CHAR=[^\\\"]|\\.|\\\"
STRING=\" {STR_CHAR}* \"
DIGITS=[0-9]+ ("_" [0-9]+)*
DECIMAL_NUM=[+-]? ([0-9]+ (\.[0-9]*)? | \.[0-9]+) ([eE][+-]?[0-9]+)?
HEXNUM=[+-]? "0" [xX] [0-9a-fA-F]+ ("_" [0-9a-fA-F]+)*
BINNUM=[+-]? "0" [bB] [01]+ ("_" [01]+)*
OCTNUM=[+-]? "0" [0-7]+ ("_" [0-7]+)*
RADIXNUM=[+-]? [0-9]{1,2} [rR] [0-9a-zA-Z]+ ("_" [0-9a-zA-Z]+)*
RATIO=[+-]? {DIGITS} "/" {DIGITS}
CHARACTER=\\([btrnf]|u[0-9a-fA-F]{4}|o[0-7]{1,3}|backspace|tab|newline|formfeed|return|space|[^\s])
BAD_LITERAL=\" ([^\\\"]|\\.|\\\")*

// An atom does not start with a character of the reader (' # @ ; ~ ^ `) or with a comma, which is whitespace.
// Further on ' ^ ~ and # are part of the name, as in a' and the gensym a#.
ATOM_START=[^\(\)\[\]\{\}\"\\',`@;\~\^ \n\r\t\#]
ATOM_CONT=[^\(\)\[\]\{\},`@; \n\r\t]
ATOM={ATOM_START}{ATOM_CONT}*

// `\DateTime`: a backslash opens a name only when no character literal ends right there, so `\a:k` is `\a`, then `:k`.
BACKSLASH_NAME=\\ ({ATOM_CONT} [a-zA-Z0-9_\-\\] {ATOM_CONT}*)?

// Anything that starts like a number is one, as the compiler reads it: `08`, `1_` and `1abc` are malformed
// numbers, never symbols. PhelLiteralSyntax tells them from the well-formed ones.
NUMBER_LIKE=[+-]? [0-9] {ATOM_CONT}*

// PHP operators as names: php/+ php/&& php/!== php/^ and php/@, where an atom would end before the @.
PHP_INTEROP_OP="php/" [+\-*/%&|!=<>\^~@.]+

// Tagged literal dispatch: #inst, #uuid, #regex, #php, #cpp, etc.
// EDN-style namespaced tags carry dotted segments and an optional `/name` part:
//   #my.app/Person, #my.app.sub/Thing
// It starts with a letter, or #_foo would be a tag: the longest match wins.
TAG_NAME=[a-zA-Z] [a-zA-Z0-9_\-]* ("." [a-zA-Z0-9_\-]+)* ("/" [a-zA-Z] [a-zA-Z0-9_\-]* ("." [a-zA-Z0-9_\-]+)*)?
TAG="#" {TAG_NAME}

// The `#:foo` of a namespaced map, `#:foo{:bar 1}`. No whitespace may stand between it and the brace.
NS_MAP_PREFIX="#:" [a-zA-Z] [a-zA-Z0-9_\-]* ("." [a-zA-Z0-9_\-]+)*

%%
<YYINITIAL> {
  {WHITE_SPACE}          { return WHITE_SPACE; }

  // Of two matches of the same length the first rule wins, so ##Inf comes before the malformed ##.
  "#?@("                 { return PhelTypes.READER_COND_SPLICE; }
  "#?("                  { return PhelTypes.READER_COND; }
  "#?@"                  { return BAD_CHARACTER; } // One token, since the editor reads only two tokens back for a typed `(`
  "#("                   { return PhelTypes.HASH_PAREN; }
  "#'"                   { return PhelTypes.VAR_QUOTE; }
  "##-Inf"               { return PhelTypes.SYMBOLIC_NUM; }
  "##Inf"                { return PhelTypes.SYMBOLIC_NUM; }
  "##NaN"                { return PhelTypes.SYMBOLIC_NUM; }
  "##" [a-zA-Z0-9_\-]*   { return BAD_CHARACTER; } // Malformed symbolic number (not ##Inf, ##-Inf, ##NaN)
  "#\""                  { yybegin(REGEX_LITERAL); return PhelTypes.REGEX_START; }
  "#_"                   { return PhelTypes.FORM_COMMENT; }
  "#{"                   { return PhelTypes.HASH_BRACE; }
  {TAG}                  { return PhelTypes.TAG; }
  {NS_MAP_PREFIX} / "{"  { return PhelTypes.NS_MAP_PREFIX; }

  {PHP_INTEROP_OP}       { return PhelTypes.SYM; }

  "^"                    { return PhelTypes.HAT; }
  "~@"                   { return PhelTypes.TILDE_AT; }
  "@"                    { return PhelTypes.DEREF; }
  "~"                    { return PhelTypes.TILDE; }
  "'"                    { return PhelTypes.QUOTE; }
  "`"                    { return PhelTypes.SYNTAX_QUOTE; }

  "("                    { return PhelTypes.PAREN1; }
  ")"                    { return PhelTypes.PAREN2; }
  "["                    { return PhelTypes.BRACKET1; }
  "]"                    { return PhelTypes.BRACKET2; }
  "{"                    { return PhelTypes.BRACE1; }
  "}"                    { return PhelTypes.BRACE2; }

  {LINE_COMMENT}         { return PhelTypes.LINE_COMMENT; }

  "nil"                  { return PhelTypes.NIL; }
  "NAN"                  { return PhelTypes.NAN; }
  "true" | "false"       { return PhelTypes.BOOL; }

  {STRING}               { return PhelTypes.STRING; }
  {RADIXNUM}             { return PhelTypes.RADIXNUM; }
  {HEXNUM}               { return PhelTypes.HEXNUM; }
  {BINNUM}               { return PhelTypes.BINNUM; }
  {OCTNUM}               { return PhelTypes.OCTNUM; }
  {RATIO}                { return PhelTypes.RATIO; }
  {DECIMAL_NUM}          { return PhelTypes.NUMBER; }
  {NUMBER_LIKE}          { return PhelTypes.NUMBER; }
  {CHARACTER}            { return PhelTypes.CHAR; }
  {BAD_LITERAL}          { return BAD_CHARACTER; }

  "::"                   { return PhelTypes.COLONCOLON; }
  ":"                    { return PhelTypes.COLON; }
  ":" {ATOM_CONT}+       { return PhelTypes.KEYWORD_TOKEN; }

  ".-"                   { return PhelTypes.DOTDASH; }
  "."                    { return PhelTypes.DOT; }

  // Last: an atom also matches nil, true, numbers and the PHP operators at the same length.
  {ATOM}                 { return PhelTypes.SYM; }
  {BACKSLASH_NAME}       { return PhelTypes.SYM; }
}

<REGEX_LITERAL> {
  ([^\\\"]|\\.)*\"       { yybegin(YYINITIAL); return PhelTypes.REGEX_BODY; } // May span lines, like a string
  // Unterminated, so it runs to the end like BAD_LITERAL: a later quote closes it, and the editor lexes again from here.
  ([^\\\"]|\\.)+         { yybegin(YYINITIAL); return BAD_CHARACTER; }
  [^]                    { yybegin(YYINITIAL); return BAD_CHARACTER; } // Consume one character so the lexer always advances
}

[^] { return BAD_CHARACTER; }
