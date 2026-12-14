// algo-primes.dsl - prime numbers up to 50 with the Sieve of Eratosthenes

limit = 50
isPrime = []
for i = 0, limit
    isPrime.append(true)
isPrime[0] = false
isPrime[1] = false

p = 2
while p * p <= limit
    if isPrime[p]
        multiple = p * p
        while multiple <= limit
            isPrime[multiple] = false
            multiple += p
    p += 1

primes = []
for n = 2, limit
    if isPrime[n]
        primes.append(n)
print "Primes up to " + limit + ": " + primes
print "How many: " + primes.size()
