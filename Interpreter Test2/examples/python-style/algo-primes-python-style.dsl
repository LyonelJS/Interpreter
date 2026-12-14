// algo-primes-python-style.dsl - prime numbers up to 50 with the Sieve of Eratosthenes

limit = 50
isPrime = []
for i = 0, limit:
    isPrime.append(True)
isPrime[0] = False
isPrime[1] = False

p = 2
while p * p <= limit:
    if isPrime[p]:
        multiple = p * p
        while multiple <= limit:
            isPrime[multiple] = False
            multiple += p
    p += 1

primes = []
for n = 2, limit:
    if isPrime[n]:
        primes.append(n)
print "Primes up to " + limit + ": " + primes
print "How many: " + primes.size()
