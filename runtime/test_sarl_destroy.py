"""Tests Python du Membre 4 (killMe, on Destroy). Lancer : python3 -m unittest discover -s runtime
IA : écrits avec l'aide de Claude, relus par le groupe."""
import unittest

from sarl_destroy import InvalidStopStateError
from sarl_initialize import InvalidStartStateError, start
from sarl_runtime import Agent, AgentState
from sarl_spawn import Runtime


class Counted(Agent):
    def __init__(self, runtime=None):
        super().__init__(runtime)
        self.destroy_calls = 0

    def on_destroy(self, occurrence):
        self.destroy_calls += 1


class SelfKilling(Counted):
    def on_initialize(self, occurrence):
        self.runtime.stop(self)  # même forme que le code généré pour killMe


class NoDestroy(Agent):
    pass


class Failing(Agent):
    def on_destroy(self, occurrence):
        raise ValueError("panne pendant le nettoyage")


class DestroyTest(unittest.TestCase):
    def test_kill_me_stops_the_calling_agent(self):
        rt = Runtime()
        a = rt.spawn(SelfKilling)
        self.assertEqual(a.state, AgentState.STOPPED)
        self.assertNotIn(a, rt.agents)

    def test_destroy_handler_runs_exactly_once(self):
        rt = Runtime()
        a = rt.spawn(Counted)
        self.assertTrue(rt.stop(a))
        self.assertEqual(a.destroy_calls, 1)
        self.assertEqual(a.state, AgentState.STOPPED)

    def test_repeated_stop_does_not_run_destroy_twice(self):
        rt = Runtime()
        a = rt.spawn(Counted)
        rt.stop(a)
        self.assertFalse(rt.stop(a))
        self.assertEqual(a.destroy_calls, 1)

    def test_agent_without_destroy_handler_stops(self):
        rt = Runtime()
        a = rt.spawn(NoDestroy)
        rt.stop(a)
        self.assertEqual(a.state, AgentState.STOPPED)

    def test_stop_on_a_never_started_agent_is_invalid(self):
        with self.assertRaises(InvalidStopStateError):
            Runtime().stop(Counted())

    def test_exception_in_destroy_still_finishes_cleanup(self):
        rt = Runtime()
        a = rt.spawn(Failing)
        with self.assertRaises(ValueError):
            rt.stop(a)
        self.assertEqual(a.state, AgentState.STOPPED)
        self.assertNotIn(a, rt.agents)

    def test_stopped_agent_cannot_resume(self):
        rt = Runtime()
        a = rt.spawn(Counted)
        rt.stop(a)
        with self.assertRaises(InvalidStartStateError):
            start(a, [], None)


if __name__ == "__main__":
    unittest.main()
