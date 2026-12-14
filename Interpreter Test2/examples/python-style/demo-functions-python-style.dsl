// demo-functions-python-style.dsl - functions, return values, recursion, built-ins

def greet(name):
    return "Hello, " + name

def add(a, b):
    return a + b

def maxOf(a, b):
    if a > b:
        return a
    else:
        return b

// A function without return produces no value
def announce():
    print "announce() ran"

print greet("World")
print add(3, 4)
print maxOf(10, 42)
announce()

// Recursion
def factorial(n):
    if n <= 1:
        return 1
    else:
        return n * factorial(n - 1)

def fib(n):
    if n < 2:
        return n
    else:
        return fib(n - 1) + fib(n - 2)

print factorial(5)
print factorial(10)
for i = 0, 10:
    print "fib(" + i + ") = " + fib(i)

// Built-in functions: range, int, float
print range(5)
print range(2, 6)
print range(10, 0, -3)
print int("42")
print int(3.99)
print float("2.5")
print float(3)

// Functions are values: they can be stored in variables and passed around
def square(x):
    return x * x

def apply(f, x):
    return f(x)

op = square
print op(7)
print apply(square, 9)

// Building a list with a loop
squares = []
for v in range(1, 6):
    squares.append(v * v)
print squares
