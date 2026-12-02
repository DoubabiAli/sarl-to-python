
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


if __name__ == "__main__":
    unittest.main()
