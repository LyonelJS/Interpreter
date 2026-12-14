// algo-bubble-sort-indonesian.dsl - sorting a list with bubble sort (nested loops, swapping by index)

fungsi bubbleSort(values)
    n = values.size()
    untuk i = 0, n - 2
        swapped = salah
        untuk j = 0, n - 2 - i
            jika values[j] > values[j + 1]
                temp = values[j]
                values[j] = values[j + 1]
                values[j + 1] = temp
                swapped = benar
        jika tidak swapped
            kembalikan values
    kembalikan values

numbers = [64, 34, 25, 12, 22, 11, 90]
cetak "Before: " + numbers
bubbleSort(numbers)
cetak "After:  " + numbers
