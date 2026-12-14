class Accumulator:
    def init(initialSum, initialLimit):
        sum = initialSum
        limit = initialLimit

    def add(val):
        sum += val

    def getSum():
        return sum

    def reachedLimit():
        if sum >= limit:
            return True
        else:
            return False

def accumulateTest():
    acc = Accumulator(0, 50)
    num = 5
    flag = True
    while not acc.reachedLimit():
        if flag and num < 10:
            acc.add(num)
            print "Added " + num + ", sum: " + acc.getSum()
        else:
            acc.add(num + 2)
            print "Added " + (num + 2) + ", sum: " + acc.getSum()
        num += 3

accumulateTest()
