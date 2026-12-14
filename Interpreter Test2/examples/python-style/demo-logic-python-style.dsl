// demo-logic-python-style.dsl - and / or stop early (short-circuit evaluation)

values = [4, 9, 7]
i = 0
// "i < 3" is false at the end, so values[3] is never read (it would be out of range)
while i < 3 and values[i] > 0:
    print "value " + values[i]
    i += 1
print "stopped at index " + i

def loud(label, result):
    print "  checking " + label
    return result

print "false and ...:"
print loud("left", False) and loud("right", True)
print "true or ...:"
print loud("left", True) or loud("right", False)
print "true and ...:"
print loud("left", True) and loud("right", True)

// in works with computed numbers and with text
half = 4 / 2
print half in [1, 2, 3]
print "ell" in "hello"
print not (5 in [1, 2])
