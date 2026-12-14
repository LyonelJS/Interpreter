/** The instruction set of the bytecode {@link VM}. The stack effect is shown as (pops -> pushes). */
public enum OpCode {
    CONST,          // push a constant                                   ( -> value)
    LOAD,           // push the value of a name                          ( -> value)
    STORE,          // assign a name (function scope, or object field)   (value -> )
    POP,            // discard the top of the stack                      (value -> )
    PRINT,          // print the top of the stack                        (value -> )
    BINARY,         // arithmetic / comparison operator                  (left right -> result)
    UNARY,          // -x, +x, not x                                     (value -> result)
    TO_BOOL,        // convert to true/false                             (value -> boolean)
    JUMP,           // go to address
    JUMP_IF_FALSE,  // go to address if the value is false               (value -> )
    JUMP_IF_TRUE,   // go to address if the value is true                (value -> )
    BUILD_LIST,     // make a list of n values                           (v1..vn -> list)
    GET_INDEX,      // list[i]                                           (list i -> value)
    SET_INDEX,      // list[i] = v                                       (list i v -> )
    SLICE,          // list[a:b:c]; arg = which of a, b, c are present   (list [a] [b] [c] -> list)
    GET_FIELD,      // obj.name                                          (obj -> value)
    SET_FIELD,      // obj.name = v                                      (obj v -> )
    CALL,           // call a named function with n arguments            (args -> result)
    CALL_METHOD,    // obj.name(args)                                    (obj args -> result)
    NEW,            // create an object of a class                       (class args -> object)
    RETURN,         // return the top of the stack                       (value -> )
    RETURN_NONE,    // return no value
    DEF_FUNCTION,   // define a function in the current scope
    CLASS_BEGIN,    // start a class                                     ( -> class)
    CLASS_FIELD,    // add a field with a default value                  (class value -> class)
    CLASS_METHOD,   // add a method                                      (class -> class)
    CLASS_END,      // define the class in the current scope             (class -> )
    FOR_RANGE_INIT, // start "for i = a, b"                              (a b -> counter)
    FOR_RANGE_NEXT, // next i, or pop the counter and jump to the exit   (counter -> counter)
    GET_ITER,       // start "for x in list"                             (list -> iterator)
    FOR_ITER        // next x, or pop the iterator and jump to the exit  (iterator -> iterator)
}
