"""Exécute un fichier Python généré par le transpileur (facultatif : le prof n'exige pas l'exécution).

Utilisation (depuis le dossier du projet) :
    python runtime/run.py generated/Integration.py ParentAgent

Crée un Runtime, lance l'agent demandé (spawn de l'agent racine), distribue les événements émis,
puis arrête tous les agents
encore vivants (leur on Destroy est appelé une fois).

IA : écrit avec l'aide de Claude, relu par le groupe.
"""
import importlib.util
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))  # pour trouver sarl_runtime

from sarl_spawn import Runtime  # noqa: E402


def main(argv):
    if len(argv) != 3:
        print("Usage : python runtime/run.py <fichier_genere.py> <NomAgentRacine>")
        return 2
    path, agent_name = argv[1], argv[2]
    spec = importlib.util.spec_from_file_location("generated_module", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)

    runtime = Runtime()
    runtime.spawn(getattr(module, agent_name))
    runtime.run()  # distribue les événements émis
    for agent in list(runtime.agents):
        runtime.stop(agent)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
