// algo-fizzbuzz.dsl - the classic FizzBuzz: if / else if chains and the % operator

for i = 1, 15
    if i % 15 == 0
        print "FizzBuzz"
    else if i % 3 == 0
        print "Fizz"
    else if i % 5 == 0
        print "Buzz"
    else
        print i
