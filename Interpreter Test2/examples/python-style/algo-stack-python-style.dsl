// algo-stack-python-style.dsl - a Stack class used to check balanced brackets

class Stack:
    items = []

    def push(item):
        items.append(item)

    def pop():
        return items.pop()

    def peek():
        return items[items.size() - 1]

    def isEmpty():
        return items.size() == 0

def isBalanced(symbols):
    stack = Stack()
    for s in symbols:
        if s == "(" or s == "[":
            stack.push(s)
        else:
            if stack.isEmpty():
                return False
            top = stack.pop()
            if s == ")" and top != "(":
                return False
            if s == "]" and top != "[":
                return False
    return stack.isEmpty()

print "( [ ] )   balanced? " + isBalanced(["(", "[", "]", ")"])
print "( [ ) ]   balanced? " + isBalanced(["(", "[", ")", "]"])
print "( ( )     balanced? " + isBalanced(["(", "(", ")"])

s = Stack()
s.push(1)
s.push(2)
s.push(3)
print "top: " + s.peek()
print "popped: " + s.pop()
print "remaining: " + s.items
