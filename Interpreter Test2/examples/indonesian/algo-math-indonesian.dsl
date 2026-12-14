// algo-math-indonesian.dsl - recursion and loops for classic number problems

fungsi gcd(a, b)
    jika b == 0
        kembalikan a
    kembalikan gcd(b, a % b)

fungsi power(base, exponent)
    jika exponent == 0
        kembalikan 1
    half = power(base, int(exponent / 2))
    jika exponent % 2 == 0
        kembalikan half * half
    kembalikan half * half * base

fungsi digitSum(n)
    total = 0
    selama n > 0
        total += n % 10
        n = int(n / 10)
    kembalikan total

fungsi collatzSteps(n)
    steps = 0
    selama n != 1
        jika n % 2 == 0
            n = n / 2
        lainnya
            n = 3 * n + 1
        steps += 1
    kembalikan steps

cetak "gcd(84, 36) = " + gcd(84, 36)
cetak "2 to the power 20 = " + power(2, 20)
cetak "3 to the power 13 = " + power(3, 13)
cetak "digit sum of 98765 = " + digitSum(98765)
cetak "Collatz steps for 27 = " + collatzSteps(27)
