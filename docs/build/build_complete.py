#!/usr/bin/env python3
"""Documentation complète de NovaFairySouls, avec pandoc et XeLaTeX.

Usage : python docs/build/build_complete.py [--tex]     (--tex : s'arrête au fichier LaTeX)
Sortie : docs/pdf/NovaFairySouls - Documentation complete.pdf
Les tableaux (configuration, jeux, niveaux, permissions, messages, API) sont générés depuis les sources.
"""
import datetime, os, re, shutil, subprocess, sys, tempfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
HERE = os.path.join(ROOT, 'docs', 'build')
CHAPTERS = os.path.join(ROOT, 'docs', 'complete', 'fr')
RES = os.path.join(ROOT, 'plugin', 'src', 'main', 'resources')
JAVA = os.path.join(ROOT, '%s', 'src', 'main', 'java', 'fr', 'novadev', 'novafairysouls', '%s')
OUT = os.path.join(ROOT, 'docs', 'pdf', 'NovaFairySouls - Documentation complete.pdf')
LEVELS = ['very-easy', 'easy', 'normal', 'hard', 'expert']


def read(*path):
    with open(os.path.join(*path), encoding='utf-8') as f:
        return f.read().replace('\r\n', '\n')


VERSION = re.search(r'<artifactId>novafairysouls-parent</artifactId>\s*<version>(.*?)</version>', read(ROOT, 'pom.xml')).group(1)


# ------------------------------------------------------------------ YAML
# Lecteur réduit aux formes utilisées dans nos fichiers : évite d'installer PyYAML.

def flow(text, i=0):
    while text[i] == ' ':
        i += 1
    if text[i] == '{':
        out, i = {}, i + 1
        while True:
            while text[i] in ' ,':
                i += 1
            if text[i] == '}':
                return out, i + 1
            end = text.index(':', i)
            out[text[i:end].strip()], i = flow(text, end + 1)
    if text[i] == '[':
        out, i = [], i + 1
        while True:
            while text[i] in ' ,':
                i += 1
            if text[i] == ']':
                return out, i + 1
            value, i = flow(text, i)
            out.append(value)
    if text[i] == "'":
        end = i + 1
        while text[end] != "'" or text[end + 1:end + 2] == "'":
            end += 2 if text[end] == "'" else 1
        return text[i + 1:end].replace("''", "'"), end + 1
    if text[i] == '"':
        end = text.index('"', i + 1)
        return text[i + 1:end], end + 1
    end = re.compile(r'[,\]}]|$').search(text, i).end()
    end = end if end == len(text) and text[-1] not in ',]}' else end - 1
    return text[i:end].strip(), end


def scalar(text):
    return flow(text)[0] if text[0] in '{[\'"' else text


def flat_yaml(name):
    """[(chemin, valeur, commentaire)] dans l'ordre du fichier ; valeur None pour une section."""
    rows, stack, comments = [], [], []
    for line in read(RES, name).splitlines():
        text = line.strip()
        if not text:
            comments = []
            continue
        if text.startswith('#'):
            comments.append(text[1:].strip())
            continue
        if text.startswith('- '):
            path, value, role = rows[-1]
            rows[-1] = (path, (value or []) + [scalar(text[2:])], role)
            continue
        indent = len(line) - len(line.lstrip())
        key, _, value = text.partition(':')
        while stack and stack[-1][0] >= indent:
            stack.pop()
        stack.append((indent, key))
        rows.append((tuple(k for _, k in stack), scalar(value.strip()) if value.strip() else None, ' '.join(comments)))
        comments = []
    return rows


def expand(name):
    """Toutes les feuilles, sections en une ligne comprises."""
    out = {}

    def add(path, value):
        if isinstance(value, dict):
            for key, item in value.items():
                add(path + (key,), item)
        elif value is not None:
            out[path] = value
    for path, value, _ in flat_yaml(name):
        add(path, value)
    return out


MESSAGES = expand('messages.yml')
DIFFICULTIES = expand('difficulties.yml')


def shown(value):
    return ', '.join(shown(v) for v in value if v != '') if isinstance(value, list) else str(value)


def plain(value):
    return re.sub(r'&(#[0-9a-fA-F]{6}|[0-9a-fk-or])', '', shown(value)).strip()


def cell(text):
    return str(text).replace('|', '\\|').replace('\n', ' ').replace('<', '\\<').replace('*', '\\*')


def code(text):
    text = str(text).replace('`', "'").replace('|', '¦')
    return '`%s`' % text if text.strip() else '*(vide)*'


def table(head, widths, rows):
    lines = ['| ' + ' | '.join(head) + ' |', '|' + '|'.join(':' + '-' * w for w in widths) + '|']
    return '\n'.join(lines + ['| ' + ' | '.join(row) + ' |' for row in rows])


# ------------------------------------------------------------------ tableaux générés

def label(key):
    value = MESSAGES.get(('fields', key.replace('.', '-')))
    if value is None:
        sys.exit('nom manquant dans messages.yml : fields.' + key)
    return cell(plain(value))


def schema(name):
    """Constante Map ou String de Schema.java : {type: 'réglages'}."""
    source = read(JAVA % ('bukkit', 'bukkit'), 'Schema.java')
    constants = {m.group(1): m.group(2) for m in re.finditer(r'String (\w+) = ((?:"[^"]*"(?:\s*\+\s*)?)+);', source)}
    strings = {k: ''.join(re.findall(r'"([^"]*)"', v)) for k, v in constants.items()}
    if name in strings:
        return strings[name]
    body = re.search(name + r' = map\((.*?)\);', source, re.S).group(1)
    body = re.sub(r'\b([A-Z]+)\b(?=\s*(?:,|\+|$))', lambda m: '"%s"' % strings[m.group(1)] if m.group(1) in strings else m.group(0), body)
    parts = re.findall(r'"([^"]*)"', re.sub(r'"\s*\+\s*"', '', body))
    return dict(zip(parts[::2], parts[1::2]))


KINDS = {'b': 'oui / non', 't': 'texte', 'l': 'liste de textes', 'i': 'objet', 'x': 'matériau', 'p': 'blocs `monde,x,y,z`'}
SOURCES = {'levels': 'niveaux', 'themes': 'thèmes', 'souls': 'identifiant de Fairy Soul', 'categories': 'catégorie', 'types': 'mode de jeu', 'worlds': 'mondes'}


def kind(spec):
    if spec[1] == 'n':
        low, high, _ = spec[2].split(':')
        return '%s à %s' % (low, high)
    if spec[1] in 'cm':
        return SOURCES.get(spec[2]) or ', '.join(code(v) for v in spec[2].split('|'))
    return KINDS[spec[1]]


def specs(text):
    return [s.split(':', 2) for s in text.split()]


def config():
    rows = []
    for path, value, role in flat_yaml('config.yml'):
        if path[0] == 'symbols' and len(path) > 1:
            continue
        rows.append([code('.'.join(path)), '*(section)*' if value is None else code(shown(value)) if value != [] else '`[]`', cell(role) or '-'])
    symbols = [[code('.'.join(p)), code(shown(v))] for p, v, _ in flat_yaml('config.yml') if p[0] == 'symbols' and len(p) > 1]
    return (table(['Clé', 'Défaut', 'Rôle'], [26, 22, 40], rows) + '\n\n## Objets des grilles\n\n'
            + 'Une liste donne un matériau par numéro : couleurs, cartes, chiffres.\n\n' + table(['Clé', 'Défaut'], [28, 60], symbols))


RULES = {
    'tictactoe': "Aligner trois cases avant l'IA.",
    'connect4': "Aligner quatre pions avant l'IA. Un clic dans une colonne y fait tomber le pion.",
    'rps': "Gagner le nombre de manches demandé. L'IA observe les habitudes du joueur.",
    'memory': 'Retourner les cartes deux par deux pour retrouver toutes les paires.',
    'simon': "Observer une suite de couleurs, puis la reproduire. Elle s'allonge à chaque tour.",
    'reflex': "Cliquer sur chaque cible avant qu'elle disparaisse.",
    'speed': 'Toucher toutes les cibles avant la fin du temps.',
    'puzzle': "Faire glisser les cases pour remettre les nombres dans l'ordre.",
    'lights': 'Éteindre toutes les lampes. Un clic inverse la lampe et ses voisines.',
    'sudoku': "Remplir la grille sans répéter un chiffre dans une ligne, une colonne ou un bloc. En 9x9, la grille défile et la dernière ligne sert à choisir le chiffre.",
    'maze': 'Atteindre la sortie. Un clic sur une case en ligne droite déplace le joueur, et la vue le suit.',
    'guess': 'Trouver un nombre dans le chat. Le jeu répond « plus » ou « moins ».',
    'blocks': "Trouver et cliquer des blocs dans le monde. Avec `ordered`, l'ordre de la liste est obligatoire.",
    'quiz': 'Répondre dans le chat, ou cliquer sur un choix.',
    'riddle': 'Résoudre une énigme, avec des indices.',
    'math': 'Résoudre des calculs. Le résultat est toujours un nombre entier.',
    'sequence': 'Trouver le nombre suivant.'}


def games():
    found = schema('CHALLENGES')
    registered = set(re.findall(r'register\("(\w+)"', read(JAVA % ('challenges', 'challenges'), 'Challenges.java')))
    if not set(found) == registered == set(RULES):
        sys.exit('modes de jeu à documenter : %s' % (set(found) ^ registered | registered ^ set(RULES)))
    out = []
    for game, text in found.items():
        rows = []
        for spec in specs(text):
            normal = DIFFICULTIES.get(('normal', game, spec[0]))
            rows.append([code(spec[0]), label(spec[0]), kind(spec), '-' if normal is None else code(shown(normal))])
        out.append('## %s (%s)\n\n%s\n\n%s' % (plain(MESSAGES[('types', game)]), game, RULES[game],
                                             table(['Réglage', 'Rôle', 'Valeurs', 'Normal'], [20, 30, 24, 14], rows)))
    return '\n\n'.join(out)


def levels():
    out = ['## Temps par niveau\n\n' + table(['Niveau', 'Temps en secondes'], [20, 20], [[code(n), DIFFICULTIES[(n, 'limits', 'time-seconds')]] for n in LEVELS])]
    for game in schema('CHALLENGES'):
        keys = []
        for path in DIFFICULTIES:
            if path[1] == game and path[2] not in keys:
                keys.append(path[2])
        if keys:
            rows = [[code(k)] + [cell(shown(DIFFICULTIES.get((n, game, k), '-'))) for n in LEVELS] for k in keys]
            out.append('### %s\n\n' % plain(MESSAGES[('types', game)]) + table(['Réglage'] + LEVELS, [22, 14, 14, 14, 14, 14], rows))
    return '\n\n'.join(out)


def elements(constant, names):
    rows = []
    for name, text in schema(constant).items():
        fields = ', '.join('%s (%s)' % (code(s[0]), kind(s)) for s in specs(text))
        rows.append([code(name), cell(plain(MESSAGES[(names, name)])), fields or 'liste `conditions`'])
    return table(['Type', 'Nom en jeu', 'Réglages'], [16, 26, 46], rows)


def permissions():
    text = read(RES, 'plugin.yml').split('permissions:')[1]
    found = re.findall(r'  ([\w.]+):\n\s+description: (.*)\n\s+default: (\w+)', text)
    return table(['Permission', 'Rôle', 'Défaut'], [30, 42, 14], [[code(p), cell(d), 'tous' if v == 'true' else v] for p, d, v in found])


def themes():
    count = {}
    for path, value, _ in flat_yaml('questions.yml'):
        count[path[0]] = len(value or [])
    return table(['Thème', 'Questions livrées'], [30, 30], [[code(k), str(v)] for k, v in count.items()])


def catalogue():
    rows = [[code('.'.join(p)), cell(plain(v)) or '-'] for p, v in MESSAGES.items()
            if p[0] not in ('admin', 'fields', 'editor', 'choices', 'help', 'help-admin') and p[-1] not in ('sound', 'particle')]
    return table(['Clé', 'Texte'], [30, 58], rows)


def api():
    source = read(JAVA % ('api', 'api'), 'FairySoulsAPI.java').split('final class Stats')[0]
    return '```\n%s\n```' % '\n'.join(m.strip() for m in re.findall(r'^    ((?:Stats|Set|List|void)[^;{]*;)', source, re.M))


def check_commands(text):
    """Chaque sous-commande du code doit être documentée, et inversement."""
    source = read(JAVA % ('bukkit', 'bukkit'), 'Commands.java')
    real = set()
    for name in ('PLAYER', 'ADMIN'):
        real |= set(re.findall(r'"(\w+)"', re.search(name + r' = List\.of\((.*?)\)', source).group(1)))
    documented = set(re.findall(r'\| .*?`/fs (\w+)', text)) | {'menu'}
    if real != documented:
        sys.exit('commandes à revoir : %s' % (real ^ documented))


def markdown():
    generated = {'VERSION': VERSION, 'CONFIG': config, 'JEUX': games, 'NIVEAUX': levels, 'PERMISSIONS': permissions, 'THEMES': themes,
                 'CONDITIONS': lambda: elements('CONDITIONS', 'condition-types'), 'RECOMPENSES': lambda: elements('REWARDS', 'reward-types'),
                 'MESSAGES': catalogue, 'API': api, 'EXEMPLE': lambda: '```\n%s\n```' % read(RES, 'souls', 'exemple.yml').strip()}
    out = []
    for name in sorted(os.listdir(CHAPTERS)):
        text = read(CHAPTERS, name)
        if 'commandes' in name:
            check_commands(text)
        out.append(re.sub(r'\{\{(\w+)\}\}', lambda m: generated[m.group(1)] if m.group(1) == 'VERSION' else generated[m.group(1)](), text).strip())
    text = '\n\n'.join(out)
    if '\u2014' in text:
        sys.exit('tiret long interdit')
    return text


# ------------------------------------------------------------------ PDF

def latex(folder):
    source = os.path.join(folder, 'doc.md')
    target = os.path.join(folder, 'doc.tex')
    with open(source, 'w', encoding='utf-8', newline='\n') as f:
        f.write(markdown())
    months = 'janvier février mars avril mai juin juillet août septembre octobre novembre décembre'.split()
    day = datetime.date.today()
    subprocess.run(['pandoc', source, '-f', 'markdown-raw_tex-tex_math_dollars-smart-implicit_figures', '-t', 'latex', '--columns=40', '--wrap=none',
                    '--syntax-highlighting=none', '--lua-filter', os.path.join(HERE, 'latex.lua'), '--template', os.path.join(HERE, 'modele.tex'),
                    '-V', 'version=' + VERSION, '-V', 'date=%d %s %d' % (day.day, months[day.month - 1], day.year), '-o', target], check=True)
    text = read(target)
    # En-tête de tableau teinté, et répété en haut de chaque page.
    text = text.replace('\\toprule\\noalign{}\n', '\\toprule\\noalign{}\n\\rowcolor{entete}\n')
    text = text.replace('{\\def\\LTcaptype', '\\Needspace{5\\baselineskip}\n{\\def\\LTcaptype')
    # Titres jamais seuls en bas de page. Le saut doit précéder un longtable, sinon il répète son en-tête trop tôt.
    for title, lines in (('section', 17), ('subsection', 11), ('subsubsection', 9)):
        text = text.replace('\n\\%s{' % title, '\n\\par\\Needspace{%d\\baselineskip}\n\\%s{' % (lines, title))
    # Marges de cellule aussi aux bords, pour que la teinte s'arrête au bord du tableau.
    text = text.replace('[]{@{}', '[]{').replace('}}@{}}', '}}}')
    text = re.sub(r'\\linewidth - (\d+)\\tabcolsep', lambda m: r'\linewidth - %d\tabcolsep' % (int(m.group(1)) + 2), text)
    text = re.sub('([\u2726\u2714])', r'{\\symboles \1}', text)
    text = re.sub(r'\\textquotesingle(?: |\{\})', '\u2019', text)
    with open(target, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    return target


def main():
    with tempfile.TemporaryDirectory() as folder:
        target = latex(folder)
        if '--tex' in sys.argv:
            shutil.copy(target, os.path.join(HERE, 'doc.tex'))
            print('LaTeX : docs/build/doc.tex')
            return
        # Trois passes : sommaire, numéros de page, puis nombre total de pages pour les couleurs de fond.
        for _ in range(3):
            run = subprocess.run(['xelatex', '-interaction=nonstopmode', '-halt-on-error', 'doc.tex'], cwd=folder, capture_output=True)
            if run.returncode:
                sys.exit('XeLaTeX a échoué :\n' + run.stdout.decode('utf-8', 'replace')[-3000:])
        log = open(os.path.join(folder, 'doc.log'), encoding='utf-8', errors='replace').read()
        os.makedirs(os.path.dirname(OUT), exist_ok=True)
        shutil.copy(os.path.join(folder, 'doc.pdf'), OUT)
        print('%s, %s pages' % (OUT, re.search(r'\((\d+) pages', log).group(1)))
        for line in sorted(set(re.findall(r'Missing character.*|Overfull \\hbox \((?:[2-9]\d|\d{3,})\..*', log)))[:20]:
            print('ATTENTION', line)


if __name__ == '__main__':
    main()
