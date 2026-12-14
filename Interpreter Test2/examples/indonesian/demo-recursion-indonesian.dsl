// demo-recursion-indonesian.dsl - recursion, and functions that call each other
// Function names are declared before the body is parsed (two passes),
// so isEven can call isOdd even though isOdd is defined later.

fungsi isEven(n)
    jika n == 0
        kembalikan benar
    kembalikan isOdd(n - 1)

fungsi isOdd(n)
    jika n == 0
        kembalikan salah
    kembalikan isEven(n - 1)

cetak isEven(10)
cetak isOdd(7)

fungsi factorial(n)
    jika n <= 1
        kembalikan 1
    kembalikan n * factorial(n - 1)

fungsi fib(n)
    jika n < 2
        kembalikan n
    kembalikan fib(n - 1) + fib(n - 2)

cetak factorial(10)
cetak factorial(15)
cetak fib(20)

// A bare return ends a function early without a value
fungsi firstNegative(values)
    untuk v dalam values
        jika v < 0
            cetak "found " + v
            kembalikan
    cetak "none found"

firstNegative([3, 8, -2, 5])
firstNegative([1, 2])
