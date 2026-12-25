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

    /** Import declaration - Member 4, Levels 2-3. Java 11. */
    public static final class ImportDecl extends Located {
        private final String qualifiedName;

        public ImportDecl(String qualifiedName, int line, int column) {
            super(line, column);
            this.qualifiedName = qualifiedName;
        }

        public String qualifiedName() { return qualifiedName; }
    }

    // ----- structure du fichier (Membre 1)
    public static final class ProgramNode extends Located {
        private final List<AgentNode> agents;
        private final List<ImportDecl> imports;

        public ProgramNode(List<AgentNode> agents, List<ImportDecl> imports, int line, int column) {
            super(line, column);
            this.agents = Collections.unmodifiableList(agents);
            this.imports = Collections.unmodifiableList(imports);
        }

        public ProgramNode(List<AgentNode> agents, int line, int column) {
            this(agents, Collections.emptyList(), line, column);
        }

        public List<AgentNode> agents() { return agents; }
        public List<ImportDecl> imports() { return imports; }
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

    // =====================================================================================
    //  NIVEAU 2 : nœuds du contrat (docs/membres/NIVEAU2_CONTRAT.md, §4)
    //  PROVISOIRE : ces nœuds appartiennent à la PR 0a du Membre 1. Ils sont écrits ici avec
    //  exactement les noms et les champs du contrat pour que le Membre 3 puisse avancer ;
    //  à aligner avec la version du Membre 1 quand sa PR arrive.
    //  IA : écrits avec l'aide de Claude.
    // =====================================================================================

    /** Un type : nom + arguments génériques. int, String, List<Integer>, Map<String, List<Integer>>... */
    public static final class TypeRef extends Located {
        private final String name;
        private final List<TypeRef> arguments;

        public TypeRef(String name, List<TypeRef> arguments, int line, int column) {
            super(line, column);
            this.name = name;
            this.arguments = Collections.unmodifiableList(arguments);
        }

        public String name() {
            return name;
        }

        public List<TypeRef> arguments() {
            return arguments;
        }

        @Override
        public String toString() {
            if (arguments.isEmpty()) return name;
            StringBuilder sb = new StringBuilder(name).append('<');
            for (int i = 0; i < arguments.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(arguments.get(i));
            }
            return sb.append('>').toString();
        }
    }

    /** var x : int = 0   /   val nom = "Max"   (type et init peuvent valoir null)  (Membre 1) */
    public static final class VarDecl extends Located implements Statement {
        private final boolean mutable;
        private final String name;
        private final TypeRef type;
        private final Expression init;

        public VarDecl(boolean mutable, String name, TypeRef type, Expression init, int line, int column) {
            super(line, column);
            this.mutable = mutable;
            this.name = name;
            this.type = type;
            this.init = init;
        }

        public boolean mutable() {
            return mutable;
        }

        public String name() {
            return name;
        }

        public TypeRef type() {
            return type;
        }

        public Expression init() {
            return init;
        }
    }

    /** Un paramètre de méthode : a : int  (Membre 1) */
    public static final class Param extends Located {
        private final String name;
        private final TypeRef type;

        public Param(String name, TypeRef type, int line, int column) {
            super(line, column);
            this.name = name;
            this.type = type;
        }

        public String name() {
            return name;
        }

        public TypeRef type() {
            return type;
        }
    }

    /** def nom(a : int) : int { ... } ; returnType vaut null s'il n'est pas écrit  (Membre 1) */
    public static final class MethodDecl extends Located {
        private final String name;
        private final List<Param> params;
        private final TypeRef returnType;
        private final List<Statement> body;

        public MethodDecl(String name, List<Param> params, TypeRef returnType, List<Statement> body,
                          int line, int column) {
            super(line, column);
            this.name = name;
            this.params = Collections.unmodifiableList(params);
            this.returnType = returnType;
            this.body = Collections.unmodifiableList(body);
        }

        public String name() {
            return name;
        }

        public List<Param> params() {
            return params;
        }

        public TypeRef returnType() {
            return returnType;
        }

        public List<Statement> body() {
            return body;
        }
    }

    /** x = valeur  (Membre 1) */
    public static final class Assign extends Located implements Statement {
        private final Expression target;
        private final Expression value;

        public Assign(Expression target, Expression value, int line, int column) {
            super(line, column);
            this.target = target;
            this.value = value;
        }

        public Expression target() {
            return target;
        }

        public Expression value() {
            return value;
        }
    }

    /** a + b, i < 3, x && y : op est le texte SARL de l'opérateur ("+", "&&"...)  (Membre 2) */
    public static final class BinaryOp extends Located implements Expression {
        private final String op;
        private final Expression left;
        private final Expression right;

        public BinaryOp(String op, Expression left, Expression right, int line, int column) {
            super(line, column);
            this.op = op;
            this.left = left;
            this.right = right;
        }

        public String op() {
            return op;
        }

        public Expression left() {
            return left;
        }

        public Expression right() {
            return right;
        }
    }

    /** !x ou -x  (Membre 2) */
    public static final class UnaryOp extends Located implements Expression {
        private final String op;
        private final Expression operand;

        public UnaryOp(String op, Expression operand, int line, int column) {
            super(line, column);
            this.op = op;
            this.operand = operand;
        }

        public String op() {
            return op;
        }

        public Expression operand() {
            return operand;
        }
    }

    /** this.x : le champ x de l'agent  (Membre 2) */
    public static final class FieldRef extends Located implements Expression {
        private final String name;

        public FieldRef(String name, int line, int column) {
            super(line, column);
            this.name = name;
        }

        public String name() {
            return name;
        }
    }

    /** f(1, 2) : appel d'une méthode de l'agent  (Membre 2) */
    public static final class Call extends Located implements Expression {
        private final String name;
        private final List<Expression> arguments;

        public Call(String name, List<Expression> arguments, int line, int column) {
            super(line, column);
            this.name = name;
            this.arguments = Collections.unmodifiableList(arguments);
        }

        public String name() {
            return name;
        }

        public List<Expression> arguments() {
            return arguments;
        }
    }

    /** liste.add(3), map.get("a") : receveur . nom ( arguments )  (Membre 2 ; traduit par M3 et M4) */
    public static final class MemberCall extends Located implements Expression {
        private final Expression receiver;
        private final String name;
        private final List<Expression> arguments;

        public MemberCall(Expression receiver, String name, List<Expression> arguments, int line, int column) {
            super(line, column);
            this.receiver = receiver;
            this.name = name;
            this.arguments = Collections.unmodifiableList(arguments);
        }

        public Expression receiver() {
            return receiver;
        }

        public String name() {
            return name;
        }

        public List<Expression> arguments() {
            return arguments;
        }
    }

    /** return valeur  ou  return ; value vaut null s'il n'y a pas de valeur  (Membre 2) */
    public static final class ReturnStatement extends Located implements Statement {
        private final Expression value;

        public ReturnStatement(Expression value, int line, int column) {
            super(line, column);
            this.value = value;
        }

        public Expression value() {
            return value;
        }
    }

    /** Une expression utilisée comme instruction : liste.add(1)  (Membre 2) */
    public static final class ExprStatement extends Located implements Statement {
        private final Expression expression;

        public ExprStatement(Expression expression, int line, int column) {
            super(line, column);
            this.expression = expression;
        }

        public Expression expression() {
            return expression;
        }
    }

    /** if (condition) { ... } else { ... } ; elseBody est vide s'il n'y a pas de else  (Membre 3) */
    public static final class IfStatement extends Located implements Statement {
        private final Expression condition;
        private final List<Statement> thenBody;
        private final List<Statement> elseBody;

        public IfStatement(Expression condition, List<Statement> thenBody, List<Statement> elseBody,
                           int line, int column) {
            super(line, column);
            this.condition = condition;
            this.thenBody = Collections.unmodifiableList(thenBody);
            this.elseBody = Collections.unmodifiableList(elseBody);
        }

        public Expression condition() {
            return condition;
        }

        public List<Statement> thenBody() {
            return thenBody;
        }

        public List<Statement> elseBody() {
            return elseBody;
        }
    }

    /** while (condition) { ... }  (Membre 3) */
    public static final class WhileStatement extends Located implements Statement {
        private final Expression condition;
        private final List<Statement> body;

        public WhileStatement(Expression condition, List<Statement> body, int line, int column) {
            super(line, column);
            this.condition = condition;
            this.body = Collections.unmodifiableList(body);
        }

        public Expression condition() {
            return condition;
        }

        public List<Statement> body() {
            return body;
        }
    }

    /** #[1, 2]  (Membre 3) */
    public static final class ListLiteral extends Located implements Expression {
        private final List<Expression> elements;

        public ListLiteral(List<Expression> elements, int line, int column) {
            super(line, column);
            this.elements = Collections.unmodifiableList(elements);
        }

        public List<Expression> elements() {
            return elements;
        }
    }

    /** #{1, 2}  (Membre 3) */
    public static final class SetLiteral extends Located implements Expression {
        private final List<Expression> elements;

        public SetLiteral(List<Expression> elements, int line, int column) {
            super(line, column);
            this.elements = Collections.unmodifiableList(elements);
        }

        public List<Expression> elements() {
            return elements;
        }
    }

    /** new ArrayList<Integer>()  (parser : Membre 3 ; vérification : M3 pour ArrayList/HashSet, M4 pour les maps) */
    public static final class NewObject extends Located implements Expression {
        private final TypeRef type;
        private final List<Expression> arguments;

        public NewObject(TypeRef type, List<Expression> arguments, int line, int column) {
            super(line, column);
            this.type = type;
            this.arguments = Collections.unmodifiableList(arguments);
        }

        public TypeRef type() {
            return type;
        }

        public List<Expression> arguments() {
            return arguments;
        }
    }

    // Membre 4 - IA : implémentation avec l'aide de ChatGPT.
    public static final class MapEntry extends Located {
        private final Expression key;
        private final Expression value;

        public MapEntry(Expression key, Expression value, int line, int column) {
            super(line, column);
            this.key = key;
            this.value = value;
        }

        public Expression key() { return key; }
        public Expression value() { return value; }
    }

    public static final class MapLiteral extends Located implements Expression {
        private final List<MapEntry> entries;

        public MapLiteral(List<MapEntry> entries, int line, int column) {
            super(line, column);
            this.entries = Collections.unmodifiableList(new java.util.ArrayList<>(entries));
        }

        public List<MapEntry> entries() { return entries; }
    }
}
