// manual_long_loop-python-style.dsl - a loop of a million steps: press Stop while it runs to cancel it
print "Starting long loop..."
i = 0
while i < 1000000:
    i += 1
    if i % 50000 == 0:
        print i
print "Done"
