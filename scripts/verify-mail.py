"""Vérifie une livraison SMTP réelle après le parcours Playwright, sans exposer les corps."""
import json
import os
import urllib.request

base = os.environ.get('MAILPIT_URL', 'http://127.0.0.1:8025')
def get(path):
    with urllib.request.urlopen(base + path, timeout=5) as response:
        return json.load(response)

messages = get('/api/v1/messages')['messages']
assert len(messages) >= 5, 'Les courriels attendus ne sont pas arrivés dans le serveur SMTP.'
reminders = [m for m in messages if 'REMINDER' in m['Subject']]
assert reminders, 'Aucun rappel réellement reçu par SMTP.'
for reminder in reminders:
    text = get('/api/v1/message/' + reminder['ID'])['Text']
    assert 'Rassemblement :' in text and 'Début :' in text
    assert 'Warning:' not in text, 'La panne météo ne doit pas produire de faux avertissement.'
print(f'SMTP vérifié : {len(messages)} courriels reçus, dont {len(reminders)} rappel(s) sans avertissement météo.')
