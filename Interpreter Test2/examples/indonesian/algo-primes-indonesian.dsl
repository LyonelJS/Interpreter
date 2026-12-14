// algo-primes-indonesian.dsl - prime numbers up to 50 with the Sieve of Eratosthenes

limit = 50
isPrime = []
untuk i = 0, limit
    isPrime.append(benar)
isPrime[0] = salah
isPrime[1] = salah

p = 2
selama p * p <= limit
    jika isPrime[p]
        multiple = p * p
        selama multiple <= limit
            isPrime[multiple] = salah
            multiple += p
    p += 1

primes = []
untuk n = 2, limit
    jika isPrime[n]
        primes.append(n)
cetak "Primes up to " + limit + ": " + primes
cetak "How many: " + primes.size()
