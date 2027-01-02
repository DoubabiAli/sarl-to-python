"""Runtime Python minimal partagé.

Le code généré commence par « from sarl_runtime import Agent » et chaque agent SARL devient
« class Nom(Agent): ». Ce fichier fixe le contrat commun entre les membres :
  - id        : identifiant unique de l'agent (uuid4, assigné à la création)
  - parent_id : UUID de l'agent qui l'a créé (spawner), None pour l'agent racine
  - state     : CREATED -> RUNNING -> STOPPING -> STOPPED
  - runtime   : objet Runtime (spawn / stop), None tant qu'il n'est pas attaché

Le cycle de vie est réparti entre les membres :
  - Runtime.spawn (Membre 2, sarl_spawn.py)      : créer l'agent et le démarrer
  - start         (Membre 3, sarl_initialize.py) : appeler on_initialize une fois
  - Runtime.stop  (Membre 4, sarl_destroy.py)    : appeler on_destroy une fois et arrêter l'agent
  - Runtime.emit / run (Membre 3, sarl_events.py) : mettre un événement en file, puis le distribuer

Utilisation (facultative : le prof n'exige pas l'exécution) :
    from sarl_spawn import Runtime
    rt = Runtime()
    root = rt.spawn(MonAgent, "Max", 20)
"""
import uuid

# IA : attribut parent_id ajouté avec l'aide de Claude, relu par le groupe


class AgentState:
    CREATED = "CREATED"
    RUNNING = "RUNNING"
    STOPPING = "STOPPING"
    STOPPED = "STOPPED"


class Agent:
    """Classe de base de tous les agents générés."""

    def __init__(self, runtime=None):
        self.id = uuid.uuid4()
        self.parent_id = None
        self.state = AgentState.CREATED
        self.runtime = runtime

    def info(self, message):
        """Traduction de info(...) de SARL."""
        print(message)



class Event:
    """Classe de base des événements générés (event en SARL)."""
