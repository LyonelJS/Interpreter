// algo-bubble-sort.dsl - sorting a list with bubble sort (nested loops, swapping by index)

def bubbleSort(values)
    n = values.size()
    for i = 0, n - 2
        swapped = false
        for j = 0, n - 2 - i
            if values[j] > values[j + 1]
                temp = values[j]
                values[j] = values[j + 1]
                values[j + 1] = temp
                swapped = true
        if not swapped
            return values
    return values

numbers = [64, 34, 25, 12, 22, 11, 90]
print "Before: " + numbers
bubbleSort(numbers)
print "After:  " + numbers
