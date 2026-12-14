// demo-logic.dsl - and / or stop early (short-circuit evaluation)

values = [4, 9, 7]
i = 0
// "i < 3" is false at the end, so values[3] is never read (it would be out of range)
while i < 3 and values[i] > 0
    print "value " + values[i]
    i += 1
print "stopped at index " + i

def loud(label, result)
    print "  checking " + label
    return result

print "false and ...:"
print loud("left", false) and loud("right", true)
print "true or ...:"
print loud("left", true) or loud("right", false)
print "true and ...:"
print loud("left", true) and loud("right", true)

// in works with computed numbers and with text
half = 4 / 2
print half in [1, 2, 3]
print "ell" in "hello"
print not (5 in [1, 2])
