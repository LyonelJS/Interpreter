// algo-bubble-sort-python-style.dsl - sorting a list with bubble sort (nested loops, swapping by index)

def bubbleSort(values):
    n = values.size()
    for i = 0, n - 2:
        swapped = False
        for j = 0, n - 2 - i:
            if values[j] > values[j + 1]:
                temp = values[j]
                values[j] = values[j + 1]
                values[j + 1] = temp
                swapped = True
        if not swapped:
            return values
    return values

numbers = [64, 34, 25, 12, 22, 11, 90]
print "Before: " + numbers
bubbleSort(numbers)
print "After:  " + numbers
