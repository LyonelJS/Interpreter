import java.util.List;

abstract class ASTNode {
    public int line = -1;
    public abstract AstKind kind();
}
