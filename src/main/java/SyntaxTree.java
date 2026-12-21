import java.util.Collections;
import java.util.List;

/**
 * L'arbre syntaxique : un petit objet par construction du langage.
 * Chaque nœud garde sa position (line, column) pour les messages d'erreur.
 *
 * Ce fichier est le CONTRAT du groupe : le Parser fabrique ces nœuds, le Semantic les vérifie,
 * le PythonGenerator les traduit. Si un membre doit changer un nœud, il prévient les autres.
 *
 * Java 11 : pas de « record » (Java 16+). Chaque nœud est une petite classe dont les champs sont
 * final, avec une méthode de lecture par champ (body(), line()...), comme le ferait un record.
 */
// IA : passage des records en classes Java 11 écrit avec l'aide de Claude, relu par le groupe
public final class SyntaxTree {

    private SyntaxTree() {
    }

    // ----- types de base
    public interface Node { int line(); int column(); }
    /** Une instruction dans un bloc. */
    public interface Statement extends Node { }
    /** Une valeur. */
    public interface Expression extends Node { }

    /** Partie commune à tous les nœuds : la position dans le fichier SARL. */
    public abstract static class Located implements Node {
        private final int line;
        private final int column;

        protected Located(int line, int column) {
            this.line = line;
            this.column = column;
        }

        @Override
        public int line() {
            return line;
        }

        @Override
        public int column() {
            return column;
        }
    }

    // ----- structure du fichier (Membre 1)
    public static final class ProgramNode extends Located {
        private final List<AgentNode> agents;

        public ProgramNode(List<AgentNode> agents, int line, int column) {
            super(line, column);
            this.agents = Collections.unmodifiableList(agents);
        }

        public List<AgentNode> agents() {
            return agents;
        }
    }

    /** members : dans l'ordre de déclaration (UsesNode, InitializeNode, DestroyNode...). */
    public static final class AgentNode extends Located {
        private final String name;
        private final List<Node> members;

        public AgentNode(String name, List<Node> members, int line, int column) {
            super(line, column);
            this.name = name;
            this.members = Collections.unmodifiableList(members);
        }

        public String name() {
            return name;
        }

        public List<Node> members() {
            return members;
        }
    }

    // ----- membres d'un agent
    /** uses Lifecycle, Logging  (Membre 2) */
    public static final class UsesNode extends Located {
        private final List<String> capabilities;

        public UsesNode(List<String> capabilities, int line, int column) {
            super(line, column);
            this.capabilities = Collections.unmodifiableList(capabilities);
        }

        public List<String> capabilities() {
            return capabilities;
        }
    }

    /** on Initialize { ... }  (Membre 3) */
    public static final class InitializeNode extends Located {
        private final List<Statement> body;

        public InitializeNode(List<Statement> body, int line, int column) {
            super(line, column);
            this.body = Collections.unmodifiableList(body);
        }

        public List<Statement> body() {
            return body;
        }
    }

    /** on Destroy [garde] { ... }  (Membre 4). guard vaut null s'il n'y a pas de garde ; sinon un BooleanLiteral. */
    public static final class DestroyNode extends Located {
        private final Expression guard;
        private final List<Statement> body;

        public DestroyNode(Expression guard, List<Statement> body, int line, int column) {
            super(line, column);
            this.guard = guard;
            this.body = Collections.unmodifiableList(body);
        }

        public Expression guard() {
            return guard;
        }

        public List<Statement> body() {
            return body;
        }
    }

    // ----- instructions
    /** info("...")  (commun) */
    public static final class InfoStatement extends Located implements Statement {
        private final Expression message;

        public InfoStatement(Expression message, int line, int column) {
            super(line, column);
            this.message = message;
        }

        public Expression message() {
            return message;
        }
    }

    /** spawn(typeof(ChildAgent), arg1, arg2)  (Membre 2) : arguments dans l'ordre */
    public static final class SpawnStatement extends Located implements Statement {
        private final String agentType;
        private final List<Expression> arguments;

        public SpawnStatement(String agentType, List<Expression> arguments, int line, int column) {
            super(line, column);
            this.agentType = agentType;
            this.arguments = Collections.unmodifiableList(arguments);
        }

        public String agentType() {
            return agentType;
        }

        public List<Expression> arguments() {
            return arguments;
        }
    }

    /** killMe  (Membre 4) */
    public static final class KillMeStatement extends Located implements Statement {
        public KillMeStatement(int line, int column) {
            super(line, column);
        }
    }

    // ----- expressions
    public static final class StringLiteral extends Located implements Expression {
        private final String value;

        public StringLiteral(String value, int line, int column) {
            super(line, column);
            this.value = value;
        }

        public String value() {
            return value;
        }
    }

    public static final class NumberLiteral extends Located implements Expression {
        private final String text;

        public NumberLiteral(String text, int line, int column) {
            super(line, column);
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /** true / false : utilisé dans la garde de on Destroy (Membre 4) et comme argument. */
    public static final class BooleanLiteral extends Located implements Expression {
        private final boolean value;

        public BooleanLiteral(boolean value, int line, int column) {
            super(line, column);
            this.value = value;
        }

        public boolean value() {
            return value;
        }
    }

    public static final class VariableRef extends Located implements Expression {
        private final String name;

        public VariableRef(String name, int line, int column) {
            super(line, column);
            this.name = name;
        }

        public String name() {
            return name;
        }
    }
}
