// algo-binary-search-python-style.dsl - binary search in a sorted list, written with a loop and with recursion

def searchLoop(values, target):
    low = 0
    high = values.size() - 1
    steps = 0
    while low <= high:
        steps += 1
        mid = int((low + high) / 2)
        if values[mid] == target:
            print "  found " + target + " at index " + mid + " after " + steps + " steps"
            return mid
        elif values[mid] < target:
            low = mid + 1
        else:
            high = mid - 1
    print "  " + target + " is not in the list"
    return -1

def searchRecursive(values, target, low, high):
    if low > high:
        return -1
    mid = int((low + high) / 2)
    if values[mid] == target:
        return mid
    if values[mid] < target:
        return searchRecursive(values, target, mid + 1, high)
    return searchRecursive(values, target, low, mid - 1)

sorted = [3, 8, 15, 21, 34, 42, 57, 63, 78, 91]
print "Loop version:"
searchLoop(sorted, 42)
searchLoop(sorted, 5)
print "Recursive version:"
print "  index of 63: " + searchRecursive(sorted, 63, 0, sorted.size() - 1)
print "  index of 3: " + searchRecursive(sorted, 3, 0, sorted.size() - 1)
