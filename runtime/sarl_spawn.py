
# IA : implémentation du spawn pour le membre 2

from sarl_runtime import Agent
from sarl_initialize import start
from sarl_destroy import stop_agent
from sarl_events import run_events


class Runtime:

    def __init__(self):
        self.agents = []
        self.events = []  # file des événements émis, pas encore distribués

    def spawn(self, agent_type, *args, spawner=None):

        # Vérifier que le type fourni est un agent
        if not isinstance(agent_type, type) or not issubclass(agent_type, Agent):
            raise TypeError("Type d'agent invalide")

        # Créer une instance du nouvel agent
        agent = agent_type(runtime=self)

        # Conserver la liste des agents
        self.agents.append(agent)

        # Récupérer l'UUID du parent
        parent_id = spawner.id if spawner is not None else None
        agent.parent_id = parent_id  # ajout fin du niveau 1 : l'agent garde l'UUID de son parent

        # Démarrer l'agent et transmettre les arguments
        start(agent, args, parent_id)

        return agent

    # MEMBRE 4 : killMe -> self.runtime.stop(self) (voir sarl_destroy.py)
    # IA : ajouté avec l'aide de Claude lors de la fin du niveau 1
    def stop(self, agent):
        return stop_agent(self, agent)

    # MEMBRE 3 (niveau 4) : emit(new Ping(1)) -> self.runtime.emit(Ping(1)) (voir sarl_events.py)
    def emit(self, event):
        self.events.append(event)

    def run(self, max_events=1000):
        run_events(self, max_events)
