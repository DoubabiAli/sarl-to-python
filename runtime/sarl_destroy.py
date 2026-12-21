"""Runtime Python du MEMBRE 4 : arrêt d'un agent (killMe) et handler Destroy.

IA : écrit avec l'aide de Claude, relu par le groupe (Membre 4).

États : CREATED -> RUNNING -> STOPPING -> STOPPED.

Règles (politique d'échec, choisie et documentée) :
  - stop sur un agent RUNNING : STOPPING, on_destroy appelé UNE fois s'il existe, retrait du
    registre, puis STOPPED. Retourne True.
  - stop répété (agent déjà STOPPING ou STOPPED) : ne fait rien, on_destroy n'est pas rappelé.
    Retourne False (stop est idempotent).
  - stop sur un agent CREATED (jamais démarré) : état invalide, InvalidStopStateError.
  - exception dans on_destroy : le nettoyage est quand même terminé (retrait du registre,
    état STOPPED), puis l'exception est relancée pour ne pas la cacher.
  - un agent STOPPED ne peut pas redémarrer : start() le refuse (voir sarl_initialize.py).
"""
from sarl_runtime import AgentState


class InvalidStopStateError(RuntimeError):
    """stop demandé sur un agent qui n'a jamais démarré."""


class DestroyOccurrence:
    """Événement Destroy (sans donnée au niveau 1)."""


def stop_agent(runtime, agent):
    if agent.state in (AgentState.STOPPING, AgentState.STOPPED):
        return False
    if agent.state != AgentState.RUNNING:
        raise InvalidStopStateError("stop impossible : l'agent est dans l'état " + str(agent.state))

    agent.state = AgentState.STOPPING
    try:
        handler = getattr(agent, "on_destroy", None)
        if handler is not None:  # un agent sans on Destroy s'arrête quand même
            handler(DestroyOccurrence())
    finally:
        if runtime is not None and agent in runtime.agents:
            runtime.agents.remove(agent)  # retrait du registre (liste du Runtime du Membre 2)
        agent.state = AgentState.STOPPED
    return True
