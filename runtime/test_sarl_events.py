"""Tests du MEMBRE 3 (niveau 4) : emit, run et distribution des événements."""
import unittest

from sarl_events import TooManyEventsError
from sarl_runtime import Agent, Event
from sarl_spawn import Runtime


class Ping(Event):
    def __init__(self, value):
        self.value = value


class Listener(Agent):
    def on_initialize(self, occurrence):
        self.received = []

    def on_Ping(self, occurrence):
        self.received.append(occurrence.value)


class Silent(Agent):
    """Un agent sans handler."""


class Killer(Listener):
    def on_Ping(self, occurrence):
        super().on_Ping(occurrence)
        self.runtime.stop(self)


class Endless(Agent):
    def on_Ping(self, occurrence):
        self.runtime.emit(Ping(0))


class Parent(Listener):
    def on_initialize(self, occurrence):
        super().on_initialize(occurrence)
        self.runtime.emit(Ping(7))
        self.child = self.runtime.spawn(Listener, spawner=self)


class EventRuntimeTest(unittest.TestCase):

    def setUp(self):
        self.runtime = Runtime()

    def test_every_listener_receives_the_event(self):
        a, b = self.runtime.spawn(Listener), self.runtime.spawn(Listener)
        self.runtime.spawn(Silent)
        self.runtime.emit(Ping(1))
        self.runtime.run()
        self.assertEqual([a.received, b.received], [[1], [1]])

    def test_event_waits_in_the_queue_until_run(self):
        a = self.runtime.spawn(Listener)
        self.runtime.emit(Ping(1))
        self.assertEqual(a.received, [])

    def test_events_arrive_in_order(self):
        a = self.runtime.spawn(Listener)
        for value in (1, 2, 3):
            self.runtime.emit(Ping(value))
        self.runtime.run()
        self.assertEqual(a.received, [1, 2, 3])

    def test_emitter_and_later_child_receive_an_event_emitted_in_initialize(self):
        parent = self.runtime.spawn(Parent)
        self.runtime.run()
        self.assertEqual([parent.received, parent.child.received], [[7], [7]])

    def test_stopped_agent_receives_nothing_more(self):
        killer, other = self.runtime.spawn(Killer), self.runtime.spawn(Listener)
        self.runtime.emit(Ping(1))
        self.runtime.emit(Ping(2))
        self.runtime.run()
        self.assertEqual([killer.received, other.received], [[1], [1, 2]])

    def test_endless_loop_raises_an_error(self):
        self.runtime.spawn(Endless)
        self.runtime.emit(Ping(0))
        with self.assertRaises(TooManyEventsError):
            self.runtime.run(max_events=50)


if __name__ == "__main__":
    unittest.main()
