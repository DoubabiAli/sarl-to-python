
# IA : implémentation du spawn pour le membre 2

from sarl_runtime import Agent
from sarl_initialize import start


class Runtime:

    def __init__(self):
        self.agents = []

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

        # Démarrer l'agent et transmettre les arguments
        start(agent, args, parent_id)

        return agent
