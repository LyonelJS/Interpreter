// demo-scoping-python-style.dsl - where variables live
// Variables belong to the function (or the program) they are assigned in.
// An if/while/for block does not start a new scope, so changes inside it are kept.

x = 1
if x == 1:
    x = 5
    y = 7
print x          // 5: the change made inside the if is kept
print y          // 7: a variable first set inside a block is still there afterwards

total = 0
for n in [1, 2, 3]:
    total += n
print total      // 6
print n          // 3: the loop variable keeps its last value

for i = 1, 4:
    total += i
print total      // 16

// A function has its own scope: assigning inside it does not change the outer variable
count = 10
def setLocal():
    count = 99
    return count
print setLocal() // 99
print count      // 10

// A function can read variables from where it was defined (lexical scope)
greeting = "Hello"
def greet(name):
    return greeting + ", " + name
print greet("Ana")

// Counted loops work with computed bounds
size = 4
for k = 1, size - 1:
    print k * k
