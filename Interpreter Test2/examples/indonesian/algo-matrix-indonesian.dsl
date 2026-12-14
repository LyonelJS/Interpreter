// algo-matrix-indonesian.dsl - nested lists as matrices: transpose and multiply

fungsi transpose(m)
    rows = m.size()
    cols = m[0].size()
    result = []
    untuk c = 0, cols - 1
        row = []
        untuk r = 0, rows - 1
            row.append(m[r][c])
        result.append(row)
    kembalikan result

fungsi multiply(a, b)
    result = []
    untuk i = 0, a.size() - 1
        row = []
        untuk j = 0, b[0].size() - 1
            total = 0
            untuk k = 0, b.size() - 1
                total += a[i][k] * b[k][j]
            row.append(total)
        result.append(row)
    kembalikan result

a = [[1, 2, 3], [4, 5, 6]]
b = [[7, 8], [9, 10], [11, 12]]
cetak "A = " + a
cetak "transpose(A) = " + transpose(a)
cetak "A x B = " + multiply(a, b)
