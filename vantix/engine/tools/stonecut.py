"""Resolves Stonecutter's version comments ("//? if >=26.3 {") for one Minecraft version.

The sources are written for the version in HOME: a branch that isn't true there is commented out, and this puts it back
when it is true for the wanted version.
"""
import re

HOME = ('26.4', {'fabric', 'sodium', 'iris'})
MARK = re.compile(r'//\?[^\n]*|/\*\?.*?\*/|(?m:^[ \t]*#\?[^\n]*)')
SWAPS = re.compile(r"[ \t]*//~ if (.*?) '(.*?)' -> '(.*?)' \{[ \t]*\n(.*?)[ \t]*//~\}[ \t]*\n", re.S)
SWAP = re.compile(r"[ \t]*//~ if (.*?) '(.*?)' -> '(.*?)'[ \t]*\n([^\n]*)")


def number(text):
    parts = tuple(map(int, text.split('.')))
    return parts + (0,) * (4 - len(parts))


def holds(condition, target):
    version, names = target

    def value(m):
        op, term = m[1], m[2]
        if term[0].isalpha():
            return str(term in names)
        a, b = number(version), number(term)
        return str({'>=': a >= b, '<=': a <= b, '<': a < b, '>': a > b, '!=': a != b, '=': a == b, '': a == b}[op])

    text = re.sub(r'([<>]=?|!=|=|)\s*([a-z_]+|\d[\d.]*)', value, condition)
    assert re.fullmatch(r'(True|False|&&|\|\||!|\(|\)|\s)*', text), (condition, text)
    return eval(text.replace('&&', ' and ').replace('||', ' or ').replace('!', ' not '))


def uncomment(text):
    lead = re.match(r'\s*', text)[0]
    body = text[len(lead):]
    if body.startswith('/*'):
        end = body.rindex('*/')
        assert not body[end + 2:].strip(), text
        body = body[2:end] + body[end + 2:]
        body = re.sub(r'/\^(?!\d)', '/*', body)
        body = re.sub(r'(?<!\d)\^/', '*/', body)
        body = re.sub(r'\^1/', '^/', re.sub(r'/\^1', '/^', body))
        return lead + body
    assert not body or body.startswith(('//', '#')), text
    return re.sub(r'(?m)^(\s*)(//|#) ?', r'\1', text)


def read(marker):
    """What a marker says: (closes a block, opens one, its condition), with None for a plain end and True for else."""
    head = marker.strip()
    head = head[3:-2] if head.startswith('/*') else head[3:] if head.startswith('//') else head[2:]
    head = head.strip()
    closes = head.startswith('}')
    head = head.removeprefix('}').strip()
    opens = head.endswith('{')
    head = head.removesuffix('{').strip()
    if not head:
        return closes, opens, None
    return closes, opens, True if head == 'else' else re.sub(r'^(else\s+if|elif|if)\s+', '', head)


def pick(branches, target):
    return next((i for i, (condition, _) in enumerate(branches) if condition is True or holds(condition, target)), None)


def resolve(text, target):
    """The text for target, a (Minecraft version, names that hold) pair."""
    out, at = [], 0
    while m := MARK.search(text, at):
        out.append(text[at:m.start()])
        branches = []
        while True:
            _, opens, condition = read(m[0])
            mine = condition
            assert condition is not None, text[max(0, m.start() - 200):m.end()]
            start = m.end()
            if not opens:
                at = re.compile(r'\n(?:[ \t]*\n)*[^\n]*').match(text, start).end()
                branches.append((condition, text[start:at]))
                break
            depth, scan = 1, start
            while depth:
                m = MARK.search(text, scan)
                assert m, text[start:start + 200]
                closes, opens, condition = read(m[0])
                depth -= closes
                if depth:
                    depth += opens
                scan = m.end()
            branches.append((mine, text[start:m.start()]))
            if condition is None:
                at = m.end()
                break
        home, want = pick(branches, HOME), pick(branches, target)
        if want is not None:
            chosen = branches[want][1]
            out.append(resolve(chosen if want == home else uncomment(chosen), target))
    out.append(text[at:])
    return ''.join(out)


def swaps(text, target):
    """The "//~ if >=26.3 'a' -> 'b'" comments, which change the line below them, or with a "{" all up to "//~}"."""
    def change(m):
        a, b = (m[2], m[3]) if holds(m[1], target) else (m[3], m[2])
        return m[4].replace(a, b)
    return SWAP.sub(change, SWAPS.sub(change, text))
