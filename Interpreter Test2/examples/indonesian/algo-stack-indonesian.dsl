// algo-stack-indonesian.dsl - a Stack class used to check balanced brackets

kelas Stack
    items = []

    fungsi push(item)
        items.append(item)

    fungsi pop()
        kembalikan items.pop()

    fungsi peek()
        kembalikan items[items.size() - 1]

    fungsi isEmpty()
        kembalikan items.size() == 0

fungsi isBalanced(symbols)
    stack = Stack()
    untuk s dalam symbols
        jika s == "(" atau s == "["
            stack.push(s)
        lainnya
            jika stack.isEmpty()
                kembalikan salah
            top = stack.pop()
            jika s == ")" dan top != "("
                kembalikan salah
            jika s == "]" dan top != "["
                kembalikan salah
    kembalikan stack.isEmpty()

cetak "( [ ] )   balanced? " + isBalanced(["(", "[", "]", ")"])
cetak "( [ ) ]   balanced? " + isBalanced(["(", "[", ")", "]"])
cetak "( ( )     balanced? " + isBalanced(["(", "(", ")"])

s = Stack()
s.push(1)
s.push(2)
s.push(3)
cetak "top: " + s.peek()
cetak "popped: " + s.pop()
cetak "remaining: " + s.items
