// demo-classes-indonesian.dsl - classes, default fields, init, methods, instances

kelas BankAccount
    // Default field values; each instance gets its own copy
    balance = 0
    owner = "unknown"

    // Constructor (the special method is always named init)
    fungsi init(name, start)
        owner = name
        balance = start

    fungsi deposit(amount)
        balance += amount

    fungsi withdraw(amount)
        jika amount <= balance
            balance -= amount
            kembalikan benar
        lainnya
            kembalikan salah

    fungsi describe()
        kembalikan owner + "'s account holds " + balance

// Two independent instances
a = BankAccount("Alice", 100)
b = BankAccount("Bob", 50)

cetak a.describe()
cetak b.describe()

// Method call that mutates the object
a.deposit(25)
cetak a.describe()

// Methods with return values
ok = a.withdraw(500)
cetak "Big withdrawal allowed? " + ok
ok = a.withdraw(40)
cetak "Small withdrawal allowed? " + ok
cetak a.describe()
cetak b.describe()

// Direct field assignment from outside the class is allowed.
// (Reading a bare field with print b.balance is not yet supported by the
// evaluator, so observe the change through a method instead.)
b.balance = 999
cetak b.describe()
