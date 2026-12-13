#!/usr/bin/env python3
"""Yerel Java API'sinde geçici kendi kayıtlarıyla uçtan uca kontrol. Harici paket gerekmez."""
import argparse
import json
import struct
import uuid
import urllib.error
import urllib.parse
import urllib.request
import zlib


def png(color):
    def chunk(kind, content):
        return struct.pack('>I', len(content)) + kind + content + struct.pack('>I', zlib.crc32(kind + content) & 0xffffffff)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 2, 2, 8, 2, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress((b'\0' + bytes(color) * 2) * 2)) + chunk(b'IEND', b''))


class SmokeCheck:
    def __init__(self, base):
        self.base = base.rstrip('/')
        self.created = []
        self.checks = []

    def request(self, method, path, payload=None, upload=None, expected=200, extra_headers=None):
        headers = {'Accept': 'application/json', **(extra_headers or {})}
        body = None
        if upload:
            part, file_part, content = upload
            boundary = 'library-' + uuid.uuid4().hex
            body = (f'--{boundary}\r\nContent-Disposition: form-data; name="{part}"\r\n'
                    'Content-Type: application/json\r\n\r\n').encode() + json.dumps(payload).encode() + b'\r\n'
            body += (f'--{boundary}\r\nContent-Disposition: form-data; name="{file_part}"; filename="check.png"\r\n'
                     'Content-Type: image/png\r\n\r\n').encode() + content + f'\r\n--{boundary}--\r\n'.encode()
            headers['Content-Type'] = 'multipart/form-data; boundary=' + boundary
        elif payload is not None:
            body = json.dumps(payload).encode()
            headers['Content-Type'] = 'application/json'
        request = urllib.request.Request(self.base + path, data=body, headers=headers, method=method)
        try:
            response = urllib.request.urlopen(request, timeout=30)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            content = response.read()
            status = response.status
            self.last_headers = response.headers
            assert status == expected, f'{method} {path}: expected {expected}, got {status}: {content[:300]!r}'
            return json.loads(content) if content and 'json' in response.headers.get('Content-Type', '') else content

    def check(self, label):
        self.checks.append(label)
        print('PASS', label)

    def run(self):
        marker = uuid.uuid4().hex[:10]
        category = self.request('POST', '/api/categories', {'name': 'Smoke ' + marker}, expected=201)
        self.created.append(('categories', category['id']))
        author_data = {'firstName': 'Smoke', 'lastName': marker, 'biography': 'İlk biyografi'}
        author = self.request('POST', '/api/authors', author_data, upload=('author', 'photo', png((20, 80, 60))), expected=201)
        self.created.append(('authors', author['id']))
        reused = self.request('POST', '/api/authors', {**author_data, 'biography': 'Değişmemeli'})
        assert reused['id'] == author['id'] and reused['biography'] == author_data['biography']
        self.check('Yazar/kategori oluşturma ve aynı yazarı değiştirmeden yeniden kullanma')
        photo = self.request('GET', f"/api/authors/{author['id']}/photo")
        assert photo == png((20, 80, 60))
        self.check('Yazar fotoğrafının gerçek byte içeriği')
        create = {'title': 'İnce ' + marker, 'publishYear': 2000, 'authorId': author['id'],
                  'categoryId': category['id'], 'description': 'şğüöçİ' * 100}
        book = self.request('POST', '/api/books', create, upload=('book', 'cover', png((40, 50, 90))), expected=201)
        self.created.append(('books', book['id']))
        path = f"/api/books/{book['id']}"
        detail = self.request('GET', path)
        assert detail['description'] == create['description']
        assert self.request('GET', path + '/cover') == png((40, 50, 90))
        cover_etag = self.last_headers.get('ETag')
        assert cover_etag and self.last_headers.get('Cache-Control') == 'no-cache, private'
        assert self.request('GET', path + '/cover', expected=304, extra_headers={'If-None-Match': cover_etag}) == b''
        self.check('Kitap, ilişkiler, uzun Türkçe metin, kapak ve koşullu GET/304')
        duplicate = self.request('POST', '/api/books', create, expected=409)
        assert duplicate.get('detail')
        self.request('POST', '/api/books', {**create, 'title': marker + ' geçersiz', 'authorId': 2147483647}, expected=400)
        self.check('Tekrar başlık ve bulunamayan ilişki engelleri')
        results = self.request('GET', '/api/books?searchTerm=' + urllib.parse.quote(marker) + '&pageSize=1')
        assert results['totalElements'] == 1 and results['items'][0]['id'] == book['id']
        canonical = self.request('GET', '/api/books?searchTerm=' + urllib.parse.quote('I\u0307nce ' + marker))
        assert canonical['totalElements'] == 1 and canonical['items'][0]['id'] == book['id']
        self.request('GET', '/api/books?pageSize=101', expected=400)
        self.check('Veritabanı araması, NFC Unicode girdisi, sayfalama ve sınırı')
        self.request('DELETE', f"/api/authors/{author['id']}", expected=409)
        self.request('DELETE', f"/api/categories/{category['id']}", expected=409)
        self.check('Görünür kitabı olan yazar ve kategori kaldırılamaz')
        updated = {key: create[key] for key in ('title', 'publishYear', 'authorId', 'categoryId', 'description')}
        updated.update(title='Güncellendi ' + marker, publishYear=2001)
        self.request('PUT', path, updated, upload=('book', 'cover', b'not an image'), expected=400)
        assert self.request('GET', path)['title'] == create['title']
        self.request('PUT', path, updated, upload=('book', 'cover', png((120, 40, 30))))
        assert self.request('GET', path + '/cover', extra_headers={'If-None-Match': cover_etag}) == png((120, 40, 30))
        assert self.last_headers.get('ETag') != cover_etag
        self.check('Geçersiz görselde değişmeme ve geçerli kapak değişimi')
        self.request('PUT', f"/api/authors/{author['id']}", {**author_data, 'biography': 'Yeni biyografi'})
        assert self.request('GET', f"/api/authors/{author['id']}")['biography'] == 'Yeni biyografi'
        self.request('PUT', f"/api/categories/{category['id']}", {'name': 'Güncel ' + marker})
        self.check('Yazar ve kategori güncelleme')
        for route in ['/books', f"/books/{book['id']}", '/authors', f"/authors/{author['id']}", '/categories',
                      f"/categories/{category['id']}", '/books/new', f"/books/{book['id']}/edit"]:
            assert b'<html' in self.request('GET', route)
        self.check('Gerçek verilerle HTML liste, detay ve form ekranları')
        self.request('DELETE', path, expected=204)
        self.request('GET', path, expected=404)
        self.request('GET', path + '/cover', expected=404, extra_headers={'If-None-Match': cover_etag})
        assert self.request('GET', '/api/books?searchTerm=' + marker)['totalElements'] == 0
        self.check('Soft delete sonrası liste, detay ve medya görünürlüğü')

    def cleanup(self):
        errors = []
        for kind, identity in reversed(self.created):
            try:
                self.request('DELETE', f'/api/{kind}/{identity}', expected=204)
            except AssertionError as error:
                # Başarılı akış kitap kaydını zaten soft delete eder; tekrar silmede 404 beklenir.
                if 'got 404:' not in str(error): errors.append(str(error))
            except Exception as error:
                errors.append(str(error))
        if errors:
            raise RuntimeError('Geçici kayıt temizliği eksik: ' + '; '.join(errors))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', default='http://127.0.0.1:8085')
    args = parser.parse_args()
    url = urllib.parse.urlparse(args.base_url)
    if url.scheme != 'http' or url.hostname not in ('localhost', '127.0.0.1', '::1') or url.path not in ('', '/') or url.username or url.password:
        parser.error('Yalnızca yerel HTTP geliştirme adresi kullanın.')
    check = SmokeCheck(args.base_url)
    try:
        check.run()
    finally:
        check.cleanup()
    print(f'OK: {len(check.checks)} akış grubu geçti; yalnızca bu çalışmada oluşturulan kayıtlar soft delete edildi.')
