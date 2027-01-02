"""Runtime Python du MEMBRE 3 (niveau 4) : distribution des événements.

emit(...) met l'événement dans la file runtime.events ; run_events vide cette file.
Un événement émis dans on Initialize est donc distribué après la fin de on Initialize.
"""
from sarl_runtime import AgentState


class TooManyEventsError(RuntimeError):
    """La file ne se vide pas : des agents se répondent sans fin."""


def dispatch(runtime, event):
    """Donne l'événement à chaque agent vivant qui a un handler pour lui (l'émetteur compris)."""
    for agent in list(runtime.agents):  # copie : un handler peut faire spawn ou killMe
        handler = getattr(agent, "on_" + type(event).__name__, None)
        if handler is not None and agent.state == AgentState.RUNNING:
            handler(event)


def run_events(runtime, max_events):
    """Distribue les événements dans leur ordre d'arrivée, jusqu'à ce que la file soit vide."""
    count = 0
    while runtime.events:
        if count == max_events:
            raise TooManyEventsError("plus de " + str(max_events) + " événements : boucle sans fin ?")
        dispatch(runtime, runtime.events.pop(0))
        count += 1
