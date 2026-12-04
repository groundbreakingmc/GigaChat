"""The pictures of the readmes, in both languages: python3 tools/readme-images/images.py ."""
import os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from chatsvg import render

L, G, S = '&#A8B878◉', '&#E58B80◉', '&c◆'
T = '&7: &#C0C0C0'
X = '&c✕ '
# The look Alex chose with /chatcolor: a gradient with a text shadow.
A = '<#ffaa00-#ffff55>$#8a2a00'
HEADS = {'Steve': '{head}', 'Alex': '{head:alex}', 'Notch': '{head:notch}', 'Herobrine': '{head:herobrine}'}
NAME = re.compile(r'((?:&[0-9a-f]\[(?:Админ|Admin|VIP)\] )?)(&[f6](?:Steve|Alex|Notch|Herobrine))\b')
# Pictures drawn at one width, to stand in a row.
ROWS = [['formats-before', 'formats-list', 'formats-after']]

USED = ['ann-broadcast', 'autoreply', 'channels-staff', 'channels-two', 'chat-delete', 'chat-mention', 'chatgame', 'emojis', 'filters-words', 'formats-after', 'formats-before', 'formats-color', 'formats-list', 'hero', 'pm-both']

def card(ru, name, balance, level):
    """The tooltip of a name in chat, as the default format shows it."""
    t = lambda r, e: r if ru else e
    return ['&7%s: &f%s' % (t('Ник', 'Name'), name),
            '&7%s: &6%s' % (t('Баланс', 'Balance'), balance),
            '&7%s: &a%s' % (t('Уровень', 'Level'), level),
            '',
            '&7' + t('Нажмите, чтобы написать', 'Click to write')]

def heads(line):
    """Puts the player's head in front of the first name of a line, before their rank."""
    if '{head' in line: return line
    return NAME.sub(lambda m: HEADS[m.group(2)[2:]] + ' ' + m.group(0), line, count=1)


def images(ru):
    t = lambda r, e: r if ru else e
    I = {}
    I['hero'] = dict(
        lines=[L + ' &c[%s] &fSteve' % t('Админ', 'Admin') + T + t('Кто со мной на дракона?', 'Who is up for the dragon?'),
               G + ' &6[VIP] &fAlex&7: ' + A + t('Продам алмазы, недорого', 'Selling diamonds, cheap') + '</>',
               '&d[%s] &6[VIP] &fAlex &8→ &7%s&8: &f' % (t('ЛС', 'PM'), t('мне', 'me')) + t('я с тобой ', 'count me in ') + '❤'],
        tooltip=['&7' + t('Нажмите, чтобы написать &fSteve', 'Click to write &fSteve')], hover=(0, 'Steve'),
        caption=(t('Клик по нику — ', 'Click a name: '), '/msg Steve'))
    I['channels-two'] = dict(
        lines=[L + ' &fSteve' + T + t('есть кто рядом?', 'anyone near?'),
               '&7' + t('Вас никто не услышал.', 'No one heard you.'),
               G + ' &fSteve' + T + t('всем привет!', 'hi everyone!')],
        caption=(t('В глобальный чат — с ', 'For the global chat, start with '), '!'))
    I['channels-prefix'] = dict(
        lines=[L + ' &fSteve' + T + t('привет', 'hello')],
        tooltip=['&#A8B878' + t('Локальный чат', 'Local chat')], hover=(0, '◉'))
    I['channels-staff'] = dict(
        lines=[G + ' &fAlex' + T + t('кто украл мои алмазы??', 'who stole my diamonds??'),
               '&c[%s] &fSteve&8: &f$#aa0000' % t('Персонал', 'Staff') + t('проверяю логи', 'checking the logs'),
               '&c[%s] &fHerobrine&8: &f$#aa0000' % t('Персонал', 'Staff') + t('это был не я', 'it was not me')],
        caption=(t('Чат персонала видит только персонал', 'Only staff see the staff chat'), ''))
    I['channels-list'] = dict(
        lines=['&7' + t('Каналы &8(сообщение без символа уходит в текущий):', 'Channels &8(a message without a symbol goes to the current one):'),
               '&a● &#A8B878%s &8(local) &a(%s)' % (t('Локальный', 'Local'), t('текущий', 'current')),
               '&7○ &#E58B80%s &8(global)' % t('Глобальный', 'Global'),
               '&8○ staff — ' + t('закрыт', 'locked')],
        tooltip=['&7' + t('Нажмите, чтобы писать сюда по умолчанию', 'Click to write here by default')], hover=(2, t('Глобальный', 'Global')),
        caption=(t('Клик: выполнит ', 'Click: runs '), '/channel global'))
    I['chat-delete'] = dict(
        lines=[X + G + ' &fAlex' + T + t('заходите на play.badserver.xyz', 'join play.badserver.xyz'),
               X + G + ' &fSteve' + T + t('это что, реклама?', 'is that an ad?')],
        tooltip=['&c' + t('Удалить это сообщение', 'Delete this message')], hover=(0, '✕'),
        caption=(t('Крестик видят только модераторы', 'Only moderators see the cross'), ''))
    I['chat-deleted'] = dict(
        lines=['&#a87b7b◉ Alex: ' + t('заходите на play.badserver.xyz', 'join play.badserver.xyz'),
               X + G + ' &fSteve' + T + t('это что, реклама?', 'is that an ad?')],
        tooltip=['&7' + t('Удалил &fSteve', 'Deleted by &fSteve')], hover=(0, 'Alex'),
        caption=(t('Так удалённое видит модератор. У игроков строки просто нет', 'How a moderator sees it. For players the line is simply gone'), ''))
    I['chat-mention'] = dict(
        lines=[G + ' &6[VIP] &fAlex&7: &e@Steve ' + A + t('ты идёшь на ивент?', 'are you coming to the event?') + '</>'],
        actionbar='&eAlex &7' + t('упомянул вас в чате', 'mentioned you in chat'))
    I['chat-lock'] = dict(
        lines=['&c&l' + t('Чат закрыл &fSteve&c.', 'The chat was closed by &fSteve&c.'),
               '&c' + t('Чат сейчас закрыт.', 'The chat is closed for now.'),
               '&a&l' + t('Чат открыл &fSteve&a.', 'The chat was opened by &fSteve&a.')])
    I['chat-spy'] = dict(
        lines=['&8[%s] ' % t('Слежка', 'Spy') + L + ' &7Alex&8: &7' + t('давай спрячем сундук тут', 'let us hide the chest here')],
        caption=(t('Локальный чат на другом конце карты, после ', 'A local chat at the other end of the map, after '), '/chatspy local'))
    I['formats-default'] = dict(
        lines=[G + ' &c[%s] &fSteve' % t('Админ', 'Admin') + T + t('добро пожаловать!', 'welcome!')],
        caption=(t('Формат ', 'The '), 'default' + t('', ' format')))
    I['formats-vip'] = dict(
        lines=[G + ' &c[%s] &6Steve&7: &f' % t('Админ', 'Admin') + t('добро пожаловать!', 'welcome!')],
        caption=(t('То же сообщение в формате ', 'The same message in the '), 'vip' + t('', ' format')))
    I['formats-head'] = dict(
        lines=[G + ' {head} &fSteve' + T + t('теперь с головой', 'now with a head')])
    def chat(name, text):
        return [G + ' &c[%s] ' % t('Админ', 'Admin') + name + 'Steve&7: ' + text + t('всем привет!', 'hi everyone!'),
                G + ' &6[VIP] ' + name + 'Alex&7: ' + A + t('привет!', 'hello!') + '</>',
                L + ' ' + name + 'Notch&7: ' + text + t('кто рядом?', 'anyone near?'),
                '&d[%s] &6[VIP] ' % t('ЛС', 'PM') + name + 'Alex &8→ &7%s&8: &f' % t('мне', 'me') + t('го в шахту', 'mine time')]
    I['formats-before'] = dict(
        lines=chat('&f', '&#C0C0C0'),
        caption=(t('Обычный формат', 'Default format'), ''))
    I['formats-list'] = dict(
        lines=['&7' + t('Выберите, как видеть чат:', 'Choose how you see chat:'),
               '&a● &fdefault &8— &7%s &a(%s)' % (t('Обычный вид', 'Standard'), t('текущий', 'current')),
               '&7○ &fvip &8— &6' + t('Золотые ники, белый текст', 'Gold names, white text'),
               '&8○ clean — ' + t('закрыт', 'locked')],
        tooltip=['&7' + t('Нажмите, чтобы выбрать', 'Click to choose')], hover=(2, 'vip'),
        caption=(t('Клик или ', 'Click, or '), '/chatformat vip'))
    I['formats-after'] = dict(
        lines=chat('&6', '&f'),
        caption=(t('Формат vip', 'VIP format'), ''))
    I['formats-card'] = dict(
        lines=[L + ' &6[VIP] &fAlex' + T + t('привет', 'hello')],
        tooltip=card(ru, 'Alex', '3.1k', 17), hover=(0, 'Alex'),
        caption=(t('Клик: вставит в чат ', 'Click: puts into the chat box '), '/msg Alex '))
    I['formats-color'] = dict(
        lines=[G + ' {head} &fSteve' + T + t('обычное сообщение', 'an ordinary message'),
               G + ' {head:alex} &fAlex&7: &6&l' + t('золотое и жирное', 'gold and bold'),
               G + ' {head:notch} &fNotch&7: <#ff5555-#5555ff>' + t('а у меня градиент', 'and mine is a gradient') + '</>',
               G + ' {head:herobrine} &fHerobrine&7: &f$#c020c0' + t('а у меня тень', 'and mine has a shadow')],
        caption=(t('Головы — с 1.21.9, тени — с 1.21.4', 'Heads: 1.21.9+, shadows: 1.21.4+'), ''))
    I['pm-both'] = dict(
        lines=['&d[%s] &7%s &8→ &fAlex&8: &f' % (t('ЛС', 'PM'), t('я', 'me')) + t('ты где?', 'where are you?'),
               '&d[%s] &fAlex &8→ &7%s&8: ' % (t('ЛС', 'PM'), t('мне', 'me')) + A + t('в шахте, иди сюда', 'in the mine, come over') + '</>'],
        tooltip=['&7' + t('Нажмите, чтобы ответить', 'Click to reply')], hover=(1, 'Alex'),
        caption=(t('Клик по нику — ', 'Click a name: '), '/msg Alex'))
    I['pm-spy'] = dict(
        lines=['&8[%s] &7Steve &8→ &7Alex&8: &7' % t('Слежка', 'Spy') + t('ты где?', 'where are you?')],
        caption=(t('Чужое личное сообщение после ', 'Someone else\'s private message, after '), '/socialspy'))
    I['pref-chatcolor'] = dict(
        lines=['&a' + t('Сообщения Steve теперь выглядят <#ff5555-#5555ff>&lтак</>&a: &f', 'Steve\'s messages now look like <#ff5555-#5555ff>&lthis</>&a: &f') + '#ff5555-#5555ff bold',
               G + ' &fSteve&7: <#ff5555-#5555ff>&l' + t('ну как вам?', 'how do you like it?') + '</>'],
        caption=(t('После ', 'After '), '/chatcolor #ff5555-#5555ff bold'))
    I['pref-groups'] = dict(
        lines=[G + ' &c[%s] &fSteve&7: &c&l' % t('Админ', 'Admin') + t('сообщение админа', 'an admin\'s message'),
               G + ' &6[VIP] &fAlex&7: <#ffaa00-#ffff55>' + t('сообщение VIP', 'a VIP\'s message') + '</>',
               G + ' &fNotch' + T + t('сообщение игрока', 'a player\'s message')])
    I['pref-ignore'] = dict(
        lines=['&7' + t('Вы больше не видите &fAlex&7 в чате.', 'You no longer see &fAlex&7 in chat.'),
               '&7' + t('Игнорируются в чате: &fAlex, Herobrine', 'Ignored in chat: &fAlex, Herobrine')],
        caption=(t('После ', 'After '), '/ignore chat Alex' + t(' и ', ' and ') + '/ignore list'))
    I['filters-caps'] = dict(
        lines=['&7' + t('Сообщение отправлено строчными буквами: пожалуйста, не пишите капсом.', 'Your message was sent in lowercase: please do not write in capitals.'),
               G + ' &fAlex' + T + t('продам алмазы срочно!!!', 'selling diamonds right now!!!')],
        caption=(t('Игрок написал ', 'The player wrote '), t('!ПРОДАМ АЛМАЗЫ СРОЧНО!!!', '!SELLING DIAMONDS RIGHT NOW!!!')))
    I['filters-words'] = dict(
        lines=[G + ' &fAlex' + T + t('ну ты и *****', 'you are such an *****'),
               G + ' &fAlex' + T + t('ну ты и *********', 'you are such an *********')],
        caption=(t('Написал ', 'Typed '), t('дурак', 'idiot') + t(', потом ', ', then ') + t('д.у.р.а.к', 'i.d.i.o.t')))
    I['filters-ads'] = dict(
        lines=['&c' + t('Реклама запрещена.', 'Advertising is not allowed.')],
        caption=(t('Игрок написал ', 'The player wrote '), t('заходите на play . badserver , com', 'join play . badserver , com')))
    I['filters-spam'] = dict(
        lines=[G + ' &fAlex' + T + t('куплю элитры', 'buying an elytra'),
               G + ' &fAlex' + T + t('куплю элитры', 'buying an elytra'),
               '&c' + t('Пожалуйста, не повторяйтесь.', 'Please do not repeat yourself.')],
        caption=(t('Третье ', 'The third '), t('куплю элитры!', 'buying an elytra!') + t(' уже не прошло', ' did not get through')))
    I['filters-protection'] = dict(
        lines=['&c' + t('Сначала пройдите пару шагов — потом можно будет писать.', 'Walk a few steps first: then you can write.')],
        caption=(t('Бот, который пишет сразу после входа, до чата не доберётся', 'A bot that writes right after joining never reaches the chat'), ''))
    I['ann-tip'] = dict(
        lines=['&8[&6%s&8] &7' % t('Совет', 'Tip') + t('Не хотите видеть советы? &f/announcements', 'Do not want these tips? &f/announcements')],
        tooltip=['&7' + t('Нажмите, чтобы выключить их', 'Click to turn them off')], hover=(0, '/announcements'),
        caption=(t('Клик: выполнит ', 'Click: runs '), '/announcements'))
    I['ann-broadcast'] = dict(
        lines=['', X + '&6&l[!] &e$#aa2200' + t('Через 10 минут ивент на спавне!', 'An event at spawn in 10 minutes!'),
               '&7— &c[%s] &fSteve' % t('Админ', 'Admin'), ''],
        caption=('', t('/broadcast Через 10 минут ивент на спавне!', '/broadcast An event at spawn in 10 minutes!')))
    I['autoreply'] = dict(
        lines=[G + ' &fAlex' + T + t('а какой тут айпи?', 'what is the ip here?'),
               '&8[&6%s&8] &7' % t('Инфо', 'Info') + t('Адрес сервера: &fplay.example.com', 'The server address is &fplay.example.com')])
    I['chatgame'] = dict(
        lines=['&6&l$#aa2200[%s]&r &7' % t('Игра', 'Game') + t('Сколько блоков в полном стаке? &8(ответ пишите в чат)', 'How many blocks are in a full stack? &8(answer in chat)'),
               G + ' &fAlex' + T + '32',
               G + ' &fSteve' + T + '64',
               '&6&l$#aa2200[%s]&r &fSteve &7' % t('Игра', 'Game') + t('победил! Ответ: &f64&7.', 'won! The answer was &f64&7.')])
    I['emojis'] = dict(
        lines=[G + ' &6[VIP] &fAlex&7: ' + A + t('спасибо ❤ ты лучший ★', 'thanks ❤ you are the best ★') + '</>'],
        caption=(t('Написал ', 'Typed '), t('спасибо :heart: ты лучший :star:', 'thanks :heart: you are the best :star:')))
    I['msg-link'] = dict(
        lines=[G + ' &fSteve' + T + t('карта тут: ', 'the map is here: ') + '&9&nhttps://map.example.com'],
        tooltip=['&7' + t('Открыть', 'Open') + ' &fhttps://map.example.com'], hover=(0, 'map.example'),
        caption=(t('Вид ссылки — ', 'The look of a link is '), 'common.link' + t(' в messages.yml', ' in messages.yml')))
    I['config-network'] = dict(
        lines=[G + ' &8[%s] &6[VIP] &fAlex' % t('сеть', 'network') + T + t('привет с выживания!', 'hello from survival!'),
               G + ' &c[%s] &fSteve' % t('Админ', 'Admin') + T + t('привет из лобби', 'hello from the lobby')],
        caption=(t('Первое сообщение пришло с другого сервера сети', 'The first message came from another server of the network'), ''))
    return I

if __name__ == '__main__':
    root = sys.argv[1]
    for lang in ('ru', 'en'):
        folder = os.path.join(root, 'images', lang)
        os.makedirs(folder, exist_ok=True)
        specs = {name: dict(spec, lines=[heads(line) for line in spec['lines']])
                 for name, spec in images(lang == 'ru').items() if name in USED}
        drawn = {name: render(**spec) for name, spec in specs.items()}
        for row in ROWS:
            widest = max(int(re.search(r'width="(\d+)"', drawn[name]).group(1)) for name in row)
            for name in row:
                drawn[name] = render(**dict(specs[name], min_width=widest))
        for name, svg in drawn.items():
            with open(os.path.join(folder, name + '.svg'), 'w', encoding='utf8') as out:
                out.write(svg)
    print(len(USED), 'pictures per language')
