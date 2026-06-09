# Reproducer — generic type-variable name collision leaks `String` into a `@RequestBody`

Minimal Spring Boot 3.5.7 / Java 25 reproducer for the AsCore bug:

> `POST`/`PUT` on a controller that combines **search** and **create/update** fails with
> `HttpMessageNotReadableException: Cannot deserialize value of type java.lang.String from Object value (START_OBJECT)`
> even though the JSON body is valid.

## Run

```bash
mvn test
```

Both tests are **green** and pin the behaviour:

| Endpoint | Controller                                       | Result |
|----------|--------------------------------------------------|--------|
| `/ok`    | `WithCreate<Item, Item>` only                    | **200**, `Item` deserialized — correct |
| `/buggy` | `WithSimpleTextSearch<Item>` + `WithCreate<Item,Item>` | **400**, body read as `java.lang.String` — bug |

## Root cause

The AsCore-style interfaces reuse the **same type-variable name `I`** for different roles:

```java
interface WithSearch<I, O>            { default List<O> search(@RequestBody I criteria){...} } // I = criteria
interface WithSimpleTextSearch<O> extends WithSearch<String, O> {}                              // pins I = String
interface WithCreate<I, O>           { default O create(@RequestBody I body){...} }             // I = entity
```

A controller that implements both:

```java
class BuggyItemController implements WithSimpleTextSearch<Item>, WithCreate<Item, Item> {}
```

has `I` bound to `String` (search) **and** to `Item` (create). In pure Java these are two
independent `TypeVariable` instances — no conflict.

The leak happens specifically in **`GenericTypeResolver.resolveType(Type, Class)`**, the method
`AbstractJackson2HttpMessageConverter#getJavaType` uses to pick the `@RequestBody` target type.
Given the bare `TypeVariable` `I` (declared by `WithCreate`) plus the controller class, it walks
the controller's interfaces and matches `I` by **name**, hitting `WithSearch<String, …>` first →
returns `String`. Jackson then chokes on the JSON object.

This is **not** issue #28904: the sibling method `GenericTypeResolver.resolveParameterType(MethodParameter, Class)`
keeps the method context and resolves the body **correctly** to `Item`. Only `resolveType(Type, Class)`
is wrong. The layered proof is in `ResolutionMechanismTest`; the pure `spring-core` 15-line proof is
in `MinimalCoreReproTest`. See `ISSUE.md` for the ready-to-file write-up.

## Fix in the library (AsCore)

Give every `@RequestBody`-bearing type variable a **unique name** so no two interfaces collide:

| Interface                      | before        | after                 |
|--------------------------------|---------------|-----------------------|
| `WithSearch` / `WithSearchSlice` | `I` (criteria) | `CRITERIA`          |
| `WithCreate`                   | `I`           | `CREATE_INPUT`        |
| `WithUpdate`                   | `I`           | `UPDATE_INPUT`        |
| `WithUpdateCustom`             | `I`           | `CUSTOM_UPDATE_INPUT` |
| `WithDeleteAll`                | `T`           | `DELETE_ITEM`         |

`O` (return) and `S` (service) stay shared — they're never a `@RequestBody`, so no risk.

## Turning it into a failing Spring reproducer

`TypeVariableCollisionTest#searchPlusCreateController_isBroken` currently asserts the *buggy*
outcome (400 / `java.lang.String`) so the build is green. Flip those assertions to
`isEqualTo(200)` / `contains("foo")` to get a red test that demonstrates the defect, suitable
for a Spring Framework issue.

Environment: Spring Boot 3.5.7 (Spring Framework 6.2.x), Java 25, Maven 3.9.x.
