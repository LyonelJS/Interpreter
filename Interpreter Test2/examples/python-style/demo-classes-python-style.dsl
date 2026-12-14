// demo-classes-python-style.dsl - classes, default fields, init, methods, instances

class BankAccount:
    // Default field values; each instance gets its own copy
    balance = 0
    owner = "unknown"

    // Constructor (the special method is always named init)
    def init(name, start):
        owner = name
        balance = start

    def deposit(amount):
        balance += amount

    def withdraw(amount):
        if amount <= balance:
            balance -= amount
            return True
        else:
            return False

    def describe():
        return owner + "'s account holds " + balance

// Two independent instances
a = BankAccount("Alice", 100)
b = BankAccount("Bob", 50)

print a.describe()
print b.describe()

// Method call that mutates the object
a.deposit(25)
print a.describe()

// Methods with return values
ok = a.withdraw(500)
print "Big withdrawal allowed? " + ok
ok = a.withdraw(40)
print "Small withdrawal allowed? " + ok
print a.describe()
print b.describe()

// Direct field assignment from outside the class is allowed.
// (Reading a bare field with print b.balance is not yet supported by the
// evaluator, so observe the change through a method instead.)
b.balance = 999
print b.describe()
