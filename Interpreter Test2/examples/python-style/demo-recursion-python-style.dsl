// demo-recursion-python-style.dsl - recursion, and functions that call each other
// Function names are declared before the body is parsed (two passes),
// so isEven can call isOdd even though isOdd is defined later.

def isEven(n):
    if n == 0:
        return True
    return isOdd(n - 1)

def isOdd(n):
    if n == 0:
        return False
    return isEven(n - 1)

print isEven(10)
print isOdd(7)

def factorial(n):
    if n <= 1:
        return 1
    return n * factorial(n - 1)

def fib(n):
    if n < 2:
        return n
    return fib(n - 1) + fib(n - 2)

print factorial(10)
print factorial(15)
print fib(20)

// A bare return ends a function early without a value
def firstNegative(values):
    for v in values:
        if v < 0:
            print "found " + v
            return
    print "none found"

firstNegative([3, 8, -2, 5])
firstNegative([1, 2])
