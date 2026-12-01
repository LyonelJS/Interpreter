// Load in GUI and press Stop — should halt within one iteration.
print "Starting long loop..."
i = 0
while i < 1000000
    i += 1
    if i % 50000 == 0
        print i
print "Done"
