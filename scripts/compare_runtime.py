#!/usr/bin/env python3
"""Exercise original C# HTTP forms + SQL Server and Java HTTP API + PostgreSQL.

Designed for the disposable GitHub Actions job, not an existing development database.
The C# helper only migrates/reads the database; all business writes go through HTTP.
"""
import html
import http.cookiejar
import json
import os
from pathlib import Path
import re
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
ARTIFACTS = ROOT / 'artifacts'
SOURCE = 'http://127.0.0.1:18086'
JAVA = 'http://127.0.0.1:18087'
HELPER = ROOT / 'verification/SourceDatabase/bin/Release/net8.0/SourceDatabase.dll'
LONG_TEXT = 'Türkçe: ığüşöç İĞÜŞÖÇ. ' * 150
RESULTS = []
OPENER = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))


def check(condition, detail):
    if not condition:
        raise AssertionError(detail)


def request(base, path, method='GET', fields=None, data=None, raw=None, content_type=None):
    headers = {}
    body = raw
    if fields is not None:
        body = urllib.parse.urlencode(fields).encode()
        headers['Content-Type'] = 'application/x-www-form-urlencoded'
    if data is not None:
        body = json.dumps(data, ensure_ascii=False).encode()
        headers['Content-Type'] = 'application/json'
    if content_type:
        headers['Content-Type'] = content_type
    req = urllib.request.Request(base + path, data=body, headers=headers, method=method)
    try:
        response = OPENER.open(req, timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        text = response.read().decode('utf-8')
        return response.status, text, response.url


def api(path, method='GET', data=None, expected=200):
    status, body, _ = request(JAVA, path, method, data=data)
    check(status == expected, f'Java {method} {path}: expected {expected}, got {status}: {body[:200]}')
    return json.loads(body) if body else None


def source_form(path, fields):
    status, body, url = request(SOURCE, path, 'POST', fields=fields)
    check(status == 200, f'C# {path} returned {status}')
    return body, url


def source_snapshot():
    result = subprocess.run(['dotnet', str(HELPER), 'snapshot'], cwd=ROOT,
                            text=True, capture_output=True, check=True)
    return json.loads(result.stdout)


def java_snapshot():
    # SQL inspects physical rows as well as soft-deleted rows, using disposable CI credentials from env.
    sql = '''select json_build_object(
      'books', coalesce((select json_agg(x) from (
        select b.id, b.title, b.publish_year as "publishYear", b.description,
        b.author_id as "authorId", b.category_id as "categoryId", b.active, b.deleted,
        a.first_name || ' ' || a.last_name as author, c.name as category, b.cover_image_path as cover
        from books b join authors a on a.id=b.author_id join categories c on c.id=b.category_id order by b.id
      ) x), '[]'::json),
      'authors', coalesce((select json_agg(x) from (
        select id, first_name as "firstName", last_name as "lastName", biography, active, deleted from authors order by id
      ) x), '[]'::json),
      'categories', coalesce((select json_agg(x) from (
        select id, name, active, deleted from categories order by id
      ) x), '[]'::json));'''
    result = subprocess.run(['psql', '-X', '-A', '-t', '-v', 'ON_ERROR_STOP=1', '-c', sql],
                            text=True, capture_output=True, check=True)
    return json.loads(result.stdout)


def canonical(snapshot):
    # Identity values and generated timestamps are not cross-database equality guarantees.
    return {table: sorted([{key: value for key, value in row.items()
                           if key not in ('id', 'authorId', 'categoryId')}
                          for row in rows], key=lambda row: json.dumps(row, sort_keys=True))
            for table, rows in snapshot.items()}


def equal_database_state():
    left, right = canonical(source_snapshot()), canonical(java_snapshot())
    check(left == right, 'Physical C# / Java database states differ')


def source_titles(path='/', fields=None):
    status, body, _ = request(SOURCE, path, 'POST' if fields is not None else 'GET', fields=fields)
    check(status == 200, 'C# listing failed')
    return [html.unescape(value).strip() for value in re.findall(
        r'<h3 class="book-title">(.*?)</h3>', body, flags=re.DOTALL)]


def book(title, year=2000, first='Yaşar', last='Kemal', category='Roman', description='Ortak açıklama'):
    return dict(title=title, publishYear=year, newAuthorFirstName=first,
                newAuthorLastName=last, newCategoryName=category, description=description)


def create_source(payload, author_id=None, category_id=None):
    fields = {'Book.Title': payload['title'], 'Book.PublishYear': payload['publishYear'],
              'Book.Description': payload.get('description', '')}
    if author_id is not None:
        fields.update({'Book.AuthorId': author_id, 'Book.CategoryId': category_id})
    else:
        fields.update(NewAuthorFirstName=payload['newAuthorFirstName'],
                      NewAuthorLastName=payload['newAuthorLastName'], NewCategoryName=payload['newCategoryName'])
    return source_form('/Books/Create', fields)


def both_create(payload):
    _, final_url = create_source(payload)
    check('/Books/Details/' in final_url, 'C# create did not reach details')
    result = api('/api/books', 'POST', payload, expected=201)
    equal_database_state()
    return int(final_url.rsplit('/', 1)[1]), result['id']


def recorded(name, operation, kind='korundu', explanation=''):
    try:
        operation()
        RESULTS.append(dict(scenario=name, result='PASS', kind=kind, explanation=explanation))
        print(f'PASS: {name}', flush=True)
    except Exception:
        RESULTS.append(dict(scenario=name, result='FAIL', kind=kind, explanation=explanation))
        raise


def run():
    check(os.getenv('PGDATABASE') == 'library_comparison_java', 'Disposable CI PostgreSQL DB required')
    for base in (SOURCE, JAVA):
        deadline = time.monotonic() + 90
        while True:
            try:
                status, _, _ = request(base, '/')
                if status == 200:
                    break
            except (OSError, urllib.error.URLError):
                pass
            if time.monotonic() > deadline:
                raise RuntimeError('Application readiness timeout')
            time.sleep(1)
    check(not source_snapshot()['books'] and not java_snapshot()['books'], 'Both databases must start empty')
    ids = {}

    def seed():
        ids['a'] = both_create(book('Ortak Kitap A', description=LONG_TEXT))
        ids['b'] = both_create(book('Ortak Kitap B', year=2001))
        ids['c'] = both_create(book('Farklı Kitap C', first='Orhan', last='Pamuk', category='Öykü'))
        check(len(source_snapshot()['authors']) == 2, 'Existing inline author must be reused')
        check(len(source_snapshot()['categories']) == 2, 'Existing inline category must be reused')
    recorded('Yeni kitap ve inline yazar/kategori oluşturma; mevcut ilişkileri kullanma', seed)

    def listing():
        check(sorted(source_titles()) == sorted(item['title'] for item in api('/api/books')['items']), 'List differs')
    recorded('Görünür kitap listesi', listing)

    def details():
        status, body, _ = request(SOURCE, '/Books/Details/' + str(ids['a'][0]))
        detail = api('/api/books/' + str(ids['a'][1]))
        check(status == 200 and LONG_TEXT.strip() in html.unescape(body), 'C# long Unicode text lost')
        check(detail['description'] == LONG_TEXT, 'Java long Unicode text lost')
        check(detail['author']['firstName'] == 'Yaşar' and detail['category']['name'] == 'Roman', 'Detail relations differ')
    recorded('Detay ve 255/2000 karakteri aşan Türkçe metin', details)

    def related_display():
        _, body, _ = request(SOURCE, '/Books/Details/' + str(ids['a'][0]))
        detail = api('/api/books/' + str(ids['a'][1]))
        # The source controller computes RelatedBooks but its Razor view never renders them.
        check('Ortak Kitap B' not in html.unescape(body), 'Source related-book presentation changed')
        check([row['title'] for row in detail['relatedBooks']] == ['Ortak Kitap B'], 'Java related-book payload differs')
    recorded('İlişkili kitapların sunulması', related_display, 'bilinçli arayüz farkı',
             'Kaynak controller hesaplar fakat Razor ekranı göstermez; Java API ilişkili kitapları sunar.')

    def searching():
        for field, value in [('SearchTerm', 'Ortak Kitap'), ('SearchTerm', 'Yaşar'), ('SearchTerm', 'Ortak açıklama'),
                             ('PublishYear', 2001)]:
            java_key = field[0].lower() + field[1:]
            source = source_titles('/Home/Search', {field: value, 'Page': 1, 'PageSize': 12})
            target = api('/api/books?' + urllib.parse.urlencode({java_key: value}))['items']
            check(sorted(source) == sorted(row['title'] for row in target), f'Search differs: {field}')
        for field in ('authorId', 'categoryId'):
            left = source_snapshot()['books'][0][field]
            right = java_snapshot()['books'][0][field]
            source = source_titles('/Home/Search', {field: left})
            target = api('/api/books?' + urllib.parse.urlencode({field: right}))['items']
            check(sorted(source) == sorted(row['title'] for row in target), f'Filter differs: {field}')
        check(len(source_titles('/Home/Search', {'SearchTerm': 'Ortak Kitap', 'Page': 2, 'PageSize': 1})) == 1,
              'C# filtered page should have one row')
        check(len(api('/api/books?searchTerm=Ortak%20Kitap&page=2&pageSize=1')['items']) == 1,
              'Java filtered page should have one row')
    recorded('Başlık/açıklama/yazar araması, yıl/ilişki filtresi ve filtreli sayfalama', searching)

    def rejected_create():
        for title, author, category, expected in [('Ortak Kitap A', None, None, 409),
                                                  ('Geçersiz ilişki', 999999, 999999, 400)]:
            before = source_snapshot()
            payload = book(title)
            create_source(payload, author, category)
            if author is not None:
                payload = dict(title=title, publishYear=2000, authorId=author, categoryId=category)
            api('/api/books', 'POST', payload, expected=expected)
            check(source_snapshot() == before, 'Rejected C# operation changed data')
            equal_database_state()
    recorded('Tekrar başlık ve geçersiz ilişki reddi; yan etki olmaması', rejected_create)

    def missing():
        _, _, url = request(SOURCE, '/Books/Details/999999')
        check('/Books/Details/999999' not in url, 'C# missing detail should redirect')
        api('/api/books/999999', expected=404)
    recorded('Bulunamayan kayıt', missing, 'HTTP sözleşmesi farklı', 'C# listeye yönlendirir; Java API 404 döner.')

    def editing():
        left = source_snapshot()['books'][0]
        right = java_snapshot()['books'][0]
        source_form('/Books/Edit', {'Book.Id': left['id'], 'Book.Title': 'Güncel Kitap A',
                    'Book.PublishYear': 2002, 'Book.AuthorId': left['authorId'],
                    'Book.CategoryId': left['categoryId'], 'Book.Description': LONG_TEXT})
        api('/api/books/' + str(right['id']), 'PUT', dict(title='Güncel Kitap A', publishYear=2002,
            authorId=right['authorId'], categoryId=right['categoryId'], description=LONG_TEXT))
        equal_database_state()
    recorded('Kitap güncelleme ve uzun açıklamayı koruma', editing)

    def relation_editing():
        left, right = source_snapshot(), java_snapshot()
        source_form('/Authors/Edit', {'Author.Id': left['authors'][0]['id'], 'Author.FirstName': 'Yaşar',
                    'Author.LastName': 'Kemal', 'Author.Biography': 'Türkçe biyografi'})
        api('/api/authors/' + str(right['authors'][0]['id']), 'PUT',
            dict(firstName='Yaşar', lastName='Kemal', biography='Türkçe biyografi'))
        source_form('/Categories/Edit', {'Category.Id': left['categories'][0]['id'], 'Category.Name': 'Güncel Roman'})
        api('/api/categories/' + str(right['categories'][0]['id']), 'PUT', dict(name='Güncel Roman'))
        equal_database_state()
    recorded('Yazar biyografisi ve kategori güncelleme', relation_editing)

    def guarded_deletes():
        left, right = source_snapshot(), java_snapshot()
        for table, route in [('authors', 'Authors'), ('categories', 'Categories')]:
            source_form('/' + route + '/Delete', {'id': left[table][0]['id']})
            api('/api/' + table + '/' + str(right[table][0]['id']), 'DELETE', expected=409)
        equal_database_state()
    recorded('Görünür kitabı olan yazar/kategori silinememesi', guarded_deletes)

    def removing():
        for key in ('a', 'b'):
            source_form('/Books/Delete', {'id': ids[key][0]})
            api('/api/books/' + str(ids[key][1]), 'DELETE', expected=204)
        equal_database_state()
        check(source_titles() == ['Farklı Kitap C'], 'Soft-deleted C# books still visible')
        check([row['title'] for row in api('/api/books')['items']] == ['Farklı Kitap C'], 'Java visibility differs')
        check(len(source_snapshot()['books']) == 3, 'Soft delete must retain physical rows')
        for table, route in [('authors', 'Authors'), ('categories', 'Categories')]:
            left, right = source_snapshot(), java_snapshot()
            source_form('/' + route + '/Delete', {'id': left[table][0]['id']})
            api('/api/' + table + '/' + str(right[table][0]['id']), 'DELETE', expected=204)
        equal_database_state()
    recorded('Soft delete, fiziksel satırları koruma ve artık boş ilişkileri kaldırma', removing)

    # Intentional differences run last, so their different data effects cannot mask parity failures above.
    def atomicity_difference():
        left_before, right_before = source_snapshot(), java_snapshot()
        payload = book('Farklı Kitap C', first='Yeni', last='Yazar', category='Yeni Kategori')
        create_source(payload)
        api('/api/books', 'POST', payload, expected=409)
        left, right = source_snapshot(), java_snapshot()
        check(len(left['books']) == len(left_before['books']), 'C# duplicate book unexpectedly created')
        check(len(left['authors']) == len(left_before['authors']) + 1 and
              len(left['categories']) == len(left_before['categories']) + 1, 'Expected C# independent relation commits')
        check(right == right_before, 'Java rejected request must not leave relations')
    recorded('Başarısız inline kitap isteğinde atomiklik farkı', atomicity_difference, 'bilinçli iyileştirme',
             'C# ayrı ilişki commitleri bırakır; Java kitap+yazar+kategoriyi birlikte geri alır/önceden reddeder.')

    def year_difference():
        before = len(source_snapshot()['books'])
        create_source(book('Sıfır yıl', year=0))
        api('/api/books', 'POST', book('Sıfır yıl', year=0), expected=400)
        check(len(source_snapshot()['books']) == before + 1, 'C# server behavior changed: year zero no longer accepted')
    recorded('Sunucuda yayın yılı doğrulaması', year_difference, 'bilinçli iyileştirme',
             'Kaynak HTML min alanı doğrudan HTTP isteğini engellemez; Java 1800..iş yılı kuralını sunucuda uygular.')


def write_report():
    ARTIFACTS.mkdir(exist_ok=True)
    (ARTIFACTS / 'runtime-comparison.json').write_text(json.dumps(RESULTS, ensure_ascii=False, indent=2))
    lines = ['# C# / Java runtime karşılaştırması', '',
             'Kaynak C# değiştirilmeden .NET 8 + SQL Server; Java 21 + PostgreSQL. İşlemler HTTP üzerinden.',
             'Kimlik ve oluşturma zamanı eşitliği beklenmez; iş alanları, ilişkiler ve soft delete bayrakları karşılaştırılır.', '',
             '| Senaryo | Sonuç | Tür | Açıklama |', '| --- | --- | --- | --- |']
    for result in RESULTS:
        lines.append('| ' + ' | '.join(result[key] for key in ('scenario', 'result', 'kind', 'explanation')) + ' |')
    lines += ['', 'Kapsam sınırı: bu sonlu senaryo kümesi tam biçimsel eşdeğerlik veya yük testi değildir.',
              'Görsel güvenliği, tüm kültür/collation kombinasyonları, authentication ve üretim dağıtımı bu karşılaştırmanın kapsamı dışındadır.']
    (ARTIFACTS / 'runtime-comparison.md').write_text('\n'.join(lines) + '\n')


if __name__ == '__main__':
    try:
        run()
    except Exception:
        if not RESULTS or RESULTS[-1]['result'] != 'FAIL':
            RESULTS.append(dict(scenario='Test ortamı / başlangıç', result='FAIL', kind='altyapı', explanation='Uygulama loglarını inceleyin.'))
        raise
    finally:
        write_report()
