// A program in the Python-style grammar (grammar/variants/python-style.ebnf)

def fib(n):
    if n < 2:
        return n
    return fib(n - 1) + fib(n - 2)

class Counter:
    count = 0

    def tick():
        count += 1

for i = 0, 9:
    print fib(i)

score = 72
if score >= 80:
    print "A"
elif score >= 70:
    print "B"
else:
    print "C"

colors = ["red", "green", "blue", "cyan"]
print colors[1:3]
for c in colors[::2]:
    print c

c = Counter()
while c.count < 3:
    c.tick()
print c.count
print True and not False
