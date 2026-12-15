#!/usr/bin/env python3
"""Validate or merge downloaded Android client config JSON files; never prints API keys."""
import argparse
import json
from pathlib import Path

PACKAGES = {f'com.dayroutine.app.{x}' for x in ('health', 'journal', 'planner', 'finance')}

def combine(files):
    info = None
    clients = {}
    for path in files:
        data = json.loads(Path(path).read_text(encoding='utf-8-sig'))
        project = data['project_info']
        if not project.get('project_id') or not project.get('project_number'):
            raise ValueError('Missing project ID or project number')
        if info is None:
            info = project
        elif (info['project_id'], info['project_number']) != (project['project_id'], project['project_number']):
            raise ValueError('All four apps must belong to the same Firebase project')
        for client in data['client']:
            ci = client['client_info']
            package = ci['android_client_info']['package_name']
            if package not in PACKAGES:
                continue
            if not ci.get('mobilesdk_app_id') or not client.get('api_key') or not client['api_key'][0].get('current_key'):
                raise ValueError(f'Incomplete client: {package}')
            if package in clients and clients[package] != client:
                raise ValueError(f'Conflicting client configs: {package}; download fresh copies')
            clients[package] = client
    missing = PACKAGES - clients.keys()
    if missing:
        raise ValueError('Missing Android clients: ' + ', '.join(sorted(missing)))
    return {'project_info': info, 'client': [clients[p] for p in sorted(clients)], 'configuration_version': '1'}

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--validate', action='store_true')
    parser.add_argument('--out', default='app/suite-google-services.json')
    parser.add_argument('files', nargs='+')
    args = parser.parse_args()
    try:
        result = combine(args.files)
        if not args.validate:
            Path(args.out).write_text(json.dumps(result, indent=2)+'\n', encoding='utf-8')
        print('Validated four Android clients in one Firebase project.')
        missing_google = [c['client_info']['android_client_info']['package_name'] for c in result['client'] if not any(o.get('client_type') == 3 and o.get('client_id') for o in c.get('oauth_client', []))]
        if missing_google:
            print('Google sign-in unavailable for: ' + ', '.join(missing_google) + '. Enable Google provider and download updated client config.')
    except (KeyError, OSError, ValueError, TypeError) as exc:
        parser.exit(1, f'Invalid configuration: {exc}\n')
