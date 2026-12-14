// algo-math-python-style.dsl - recursion and loops for classic number problems

def gcd(a, b):
    if b == 0:
        return a
    return gcd(b, a % b)

def power(base, exponent):
    if exponent == 0:
        return 1
    half = power(base, int(exponent / 2))
    if exponent % 2 == 0:
        return half * half
    return half * half * base

def digitSum(n):
    total = 0
    while n > 0:
        total += n % 10
        n = int(n / 10)
    return total

def collatzSteps(n):
    steps = 0
    while n != 1:
        if n % 2 == 0:
            n = n / 2
        else:
            n = 3 * n + 1
        steps += 1
    return steps

print "gcd(84, 36) = " + gcd(84, 36)
print "2 to the power 20 = " + power(2, 20)
print "3 to the power 13 = " + power(3, 13)
print "digit sum of 98765 = " + digitSum(98765)
print "Collatz steps for 27 = " + collatzSteps(27)
