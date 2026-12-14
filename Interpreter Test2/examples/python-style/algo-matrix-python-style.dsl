// algo-matrix-python-style.dsl - nested lists as matrices: transpose and multiply

def transpose(m):
    rows = m.size()
    cols = m[0].size()
    result = []
    for c = 0, cols - 1:
        row = []
        for r = 0, rows - 1:
            row.append(m[r][c])
        result.append(row)
    return result

def multiply(a, b):
    result = []
    for i = 0, a.size() - 1:
        row = []
        for j = 0, b[0].size() - 1:
            total = 0
            for k = 0, b.size() - 1:
                total += a[i][k] * b[k][j]
            row.append(total)
        result.append(row)
    return result

a = [[1, 2, 3], [4, 5, 6]]
b = [[7, 8], [9, 10], [11, 12]]
print "A = " + a
print "transpose(A) = " + transpose(a)
print "A x B = " + multiply(a, b)
