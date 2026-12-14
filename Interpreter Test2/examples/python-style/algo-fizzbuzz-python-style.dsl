// algo-fizzbuzz-python-style.dsl - the classic FizzBuzz: if / else if chains and the % operator

for i = 1, 15:
    if i % 15 == 0:
        print "FizzBuzz"
    elif i % 3 == 0:
        print "Fizz"
    elif i % 5 == 0:
        print "Buzz"
    else:
        print i
