// algo-binary-search-indonesian.dsl - binary search in a sorted list, written with a loop and with recursion

fungsi searchLoop(values, target)
    low = 0
    high = values.size() - 1
    steps = 0
    selama low <= high
        steps += 1
        mid = int((low + high) / 2)
        jika values[mid] == target
            cetak "  found " + target + " at index " + mid + " after " + steps + " steps"
            kembalikan mid
        lainjika values[mid] < target
            low = mid + 1
        lainnya
            high = mid - 1
    cetak "  " + target + " is not in the list"
    kembalikan -1

fungsi searchRecursive(values, target, low, high)
    jika low > high
        kembalikan -1
    mid = int((low + high) / 2)
    jika values[mid] == target
        kembalikan mid
    jika values[mid] < target
        kembalikan searchRecursive(values, target, mid + 1, high)
    kembalikan searchRecursive(values, target, low, mid - 1)

sorted = [3, 8, 15, 21, 34, 42, 57, 63, 78, 91]
cetak "Loop version:"
searchLoop(sorted, 42)
searchLoop(sorted, 5)
cetak "Recursive version:"
cetak "  index of 63: " + searchRecursive(sorted, 63, 0, sorted.size() - 1)
cetak "  index of 3: " + searchRecursive(sorted, 3, 0, sorted.size() - 1)
