#!/usr/bin/env python3
"""Run the opt-in race test in a freshly created, disposable local database."""
import argparse
import getpass
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pg-bin', type=Path, help='Directory containing psql (e.g. Postgres.app bin)')
    parser.add_argument('--maven-repo-local', type=Path)
    parser.add_argument('--offline', action='store_true')
    args = parser.parse_args()
    psql = str(args.pg_bin / 'psql') if args.pg_bin else shutil.which('psql')
    if not psql:
        parser.error('psql is required; supply --pg-bin if it is not on PATH')
    # This runner deliberately uses the local Unix socket, never the application's .env.
    admin = [psql, '-X', '-v', 'ON_ERROR_STOP=1', '-h', '/tmp', '-p', '5432',
             '-U', getpass.getuser(), '-d', 'postgres']
    name = 'library_concurrency_' + secrets.token_hex(6)
    password = secrets.token_hex(24)
    role_created = database_created = False

    def sql(statement):
        result = subprocess.run(admin, input=statement, text=True, capture_output=True)
        if result.returncode:
            # Do not echo SQL: CREATE ROLE contains the generated test password.
            raise RuntimeError('Local PostgreSQL setup/cleanup failed (requires local CREATEDB and CREATEROLE)')

    try:
        sql(f"CREATE ROLE {name} LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD '{password}';")
        role_created = True
        sql(f'CREATE DATABASE {name} OWNER {name};')
        database_created = True
        env = os.environ.copy()
        env.update(LIBRARY_POSTGRES_TEST_URL=f'jdbc:postgresql://127.0.0.1:5432/{name}',
                   LIBRARY_POSTGRES_TEST_USERNAME=name, LIBRARY_POSTGRES_TEST_PASSWORD=password)
        command = ['mvn', '-B', '-ntp']
        if args.offline:
            command.append('-o')
        if args.maven_repo_local:
            command.append(f'-Dmaven.repo.local={args.maven_repo_local.resolve()}')
        command += ['-Dtest=BookCreatePostgresConcurrencyTest', 'test']
        print('Testing five overlapping request pairs in an isolated PostgreSQL database.', flush=True)
        return subprocess.run(command, cwd=ROOT / 'backend-java', env=env).returncode
    finally:
        # Names are generated internally, never accepted from user input or .env.
        if database_created:
            sql(f'DROP DATABASE {name} WITH (FORCE);')
        if role_created:
            sql(f'DROP ROLE {name};')
        print('Disposable PostgreSQL database and role removed.', flush=True)


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (RuntimeError, OSError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
