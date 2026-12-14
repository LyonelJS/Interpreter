// demo-functions-indonesian.dsl - functions, return values, recursion, built-ins

fungsi greet(name)
    kembalikan "Hello, " + name

fungsi add(a, b)
    kembalikan a + b

fungsi maxOf(a, b)
    jika a > b
        kembalikan a
    lainnya
        kembalikan b

// A function without return produces no value
fungsi announce()
    cetak "announce() ran"

cetak greet("World")
cetak add(3, 4)
cetak maxOf(10, 42)
announce()

// Recursion
fungsi factorial(n)
    jika n <= 1
        kembalikan 1
    lainnya
        kembalikan n * factorial(n - 1)

fungsi fib(n)
    jika n < 2
        kembalikan n
    lainnya
        kembalikan fib(n - 1) + fib(n - 2)

cetak factorial(5)
cetak factorial(10)
untuk i = 0, 10
    cetak "fib(" + i + ") = " + fib(i)

// Built-in functions: range, int, float
cetak range(5)
cetak range(2, 6)
cetak range(10, 0, -3)
cetak int("42")
cetak int(3.99)
cetak float("2.5")
cetak float(3)

// Functions are values: they can be stored in variables and passed around
fungsi square(x)
    kembalikan x * x

fungsi apply(f, x)
    kembalikan f(x)

op = square
cetak op(7)
cetak apply(square, 9)

// Building a list with a loop
squares = []
untuk v dalam range(1, 6)
    squares.append(v * v)
cetak squares
