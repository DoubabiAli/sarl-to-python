
# IA : tests de spawn et des UUID

import unittest

from sarl_runtime import Agent, AgentState
from sarl_spawn import Runtime


class ChildAgent(Agent):

    def on_initialize(self, occurrence):
        self.received = occurrence


class SpawnRuntimeTest(unittest.TestCase):

    def test_two_spawned_agents_have_different_uuids(self):
        runtime = Runtime()

        agent1 = runtime.spawn(ChildAgent)
        agent2 = runtime.spawn(ChildAgent)

        self.assertNotEqual(agent1.id, agent2.id)
        self.assertEqual(agent1.state, AgentState.RUNNING)
        self.assertEqual(agent2.state, AgentState.RUNNING)

    def test_spawner_uuid_is_preserved(self):
        runtime = Runtime()
        parent = Agent(runtime=runtime)

        child = runtime.spawn(
            ChildAgent,
            "Ali",
            20,
            spawner=parent
        )

        self.assertEqual(child.received.spawner, parent.id)
        self.assertEqual(child.received.parameters, ["Ali", 20])


# ----- tests ajoutés lors de la fin du niveau 1 (IA : écrits avec l'aide de Claude)

class Parent(Agent):
    def on_initialize(self, occurrence):
        # même forme que le code généré : self.runtime.spawn(ChildAgent, "Max", 20, spawner=self)
        self.child = self.runtime.spawn(ChildAgent, "Max", 20, spawner=self)


class SpawnRuntimeExtraTest(unittest.TestCase):

    def test_spawning_a_known_agent_produces_a_real_instance(self):
        runtime = Runtime()
        agent = runtime.spawn(ChildAgent)
        self.assertIsInstance(agent, ChildAgent)
        self.assertIs(agent.runtime, runtime)
        self.assertIn(agent, runtime.agents)

    def test_child_keeps_the_uuid_of_its_parent(self):
        runtime = Runtime()
        parent = runtime.spawn(Parent)
        self.assertEqual(parent.child.parent_id, parent.id)
        self.assertEqual(parent.child.received.parameters, ["Max", 20])

    def test_root_agent_has_no_parent(self):
        agent = Runtime().spawn(ChildAgent)
        self.assertIsNone(agent.parent_id)
        self.assertIsNone(agent.received.spawner)

    def test_unknown_agent_type_is_rejected(self):
        with self.assertRaises(TypeError):
            Runtime().spawn(int)


if __name__ == "__main__":
    unittest.main()
