#!/usr/bin/env python3
"""Hook PreToolUse de Claude Code : protège la base de données PostgreSQL.

Claude Code lance ce script avant chaque commande Bash et lui envoie, sur
l'entrée standard, un JSON qui décrit la commande :
    {"tool_name": "Bash", "tool_input": {"command": "psql -d bxji_dev"}, ...}

Réponse par le code de sortie :
    0 -> la commande peut continuer ;
    2 -> la commande est bloquée, et le texte écrit sur stderr est renvoyé à Claude.

Voir la règle correspondante dans CLAUDE.md (section « Règles »).
"""

import json
import sys

# Morceaux de texte interdits dans une commande Bash (comparés en minuscules).
MOTIFS_INTERDITS = (
    "psql",
    "pg_dump",
    "pg_restore",
    "dropdb",
    "flyway:clean",
    "flyway clean",
    "drop database",
    "drop table",
    "truncate",
)

MESSAGE = """Commande bloquée par le hook .claude/hooks/proteger_base.py.

Elle contient {motifs}. La base PostgreSQL contient les données de l'équipe
(et, plus tard, celles des jeunes de l'ASBL).
Règle du projet (CLAUDE.md) : Claude ne lance jamais de commande qui lit,
modifie ou vide la base. Un changement de schéma passe par une nouvelle
migration Flyway.

Si cette commande est vraiment nécessaire, explique pourquoi à l'utilisateur :
c'est à lui de la lancer lui-même (par exemple avec « ! » dans le prompt).
"""


def main():
    try:
        donnees = json.load(sys.stdin)
        commande = donnees["tool_input"]["command"].lower()
    except (json.JSONDecodeError, KeyError, TypeError, AttributeError):
        # Entrée illisible : on bloque par prudence plutôt que de laisser passer.
        print("Hook proteger_base : description de la commande illisible, "
              "commande bloquée par prudence.", file=sys.stderr)
        return 2

    trouves = [motif for motif in MOTIFS_INTERDITS if motif in commande]
    if trouves:
        motifs = " et ".join(f"« {motif} »" for motif in trouves)
        print(MESSAGE.format(motifs=motifs), file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
