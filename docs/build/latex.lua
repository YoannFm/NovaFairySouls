-- Code en ligne coupable en fin de ligne, et blocs de code sur fond teinté.
local special = {
  ['\\'] = '\\textbackslash{}', ['{'] = '\\{', ['}'] = '\\}', ['$'] = '\\$', ['&'] = '\\&', ['#'] = '\\#',
  ['%'] = '\\%', ['_'] = '\\_', ['^'] = '\\textasciicircum{}', ['~'] = '\\textasciitilde{}',
}

function Code(element)
  local out = {}
  for place, point in utf8.codes(element.text) do
    local char = utf8.char(point)
    -- « ¦ » remplace la barre verticale, qui couperait la cellule du tableau.
    if char == '¦' then char = '|' end
    table.insert(out, special[char] or char)
    if place > 1 and char:match('^[%._/,;:=%-]$') then
      table.insert(out, '\\allowbreak{}')
    end
  end
  return pandoc.RawInline('latex', '\\code{' .. table.concat(out) .. '}')
end

function CodeBlock(element)
  local _, lines = element.text:gsub('\n', '')
  -- Un bloc court reste entier sur une page.
  return pandoc.RawBlock('latex', '\\begin{bloc}' .. (lines < 32 and '[unbreakable]' or '') .. '\n\\begin{Verbatim}[breaklines,breakanywhere,fontsize=\\small]\n'
    .. element.text .. '\n\\end{Verbatim}\n\\end{bloc}')
end
