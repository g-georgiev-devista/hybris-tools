# Hybris Enterprise Patterns Reference

## Dependency Injection in Hybris

Hybris uses **Spring Framework XML configuration**, not Spring Boot annotations. Understanding this is critical for tracing code.

### The Alias Pattern

Hybris uses aliases to allow customization without modifying platform code:

```xml
<!-- Platform defines a default implementation -->
<bean id="defaultCartService" class="de.hybris.platform.order.impl.DefaultCartService">
    <property name="modelService" ref="modelService"/>
</bean>
<alias name="defaultCartService" alias="cartService"/>

<!-- Custom extension overrides by redefining the alias -->
<alias name="myCustomCartService" alias="cartService"/>
<bean id="myCustomCartService" class="com.mycompany.core.services.impl.MyCartService"
      parent="defaultCartService">
    <!-- Additional or overridden properties -->
</bean>
```

**How to trace:**
1. Find where the bean is injected (look for `ref="cartService"`)
2. Search `*-spring.xml` files for `alias.*cartService`
3. The LAST alias definition wins (extension load order matters)

### Parent Bean Inheritance

Custom beans often extend platform beans using `parent`:

```xml
<bean id="customService" parent="defaultPlatformService">
    <property name="additionalDependency" ref="someDependency"/>
</bean>
```

This inherits all properties from parent and can override specific ones.

### List Injection (Strategy Pattern)

Hybris frequently injects lists of strategies/handlers:

```xml
<bean id="compositeHandler" class="...CompositeHandler">
    <property name="handlers">
        <list>
            <ref bean="handler1"/>
            <ref bean="handler2"/>
            <ref bean="customHandler"/>  <!-- Custom addition -->
        </list>
    </property>
</bean>
```

**To add custom behavior:** Add your bean to the list, don't replace the whole thing.

### Merge Collections

Use `merge="true"` to add to parent's collection:

```xml
<bean id="customBean" parent="parentBean">
    <property name="strategies" merge="true">
        <list>
            <ref bean="myCustomStrategy"/>
        </list>
    </property>
</bean>
```

---

## The Layered Architecture

### Request Flow (Storefront)

```
Browser Request
    ↓
Controller (@RequestMapping)
    ↓
Facade (business orchestration, no direct model access)
    ↓
Service (business logic, works with Models)
    ↓
DAO / FlexibleSearch (data access)
    ↓
Database
```

### Layer Responsibilities

| Layer | Package Pattern | Responsibility |
|-------|-----------------|----------------|
| **Controller** | `*.controllers.*` | HTTP handling, form binding, view resolution |
| **Facade** | `*.facades.*` | Orchestrates services, converts Model->Data |
| **Populator** | `*.populators.*` | Converts single Model->Data or vice versa |
| **Converter** | `*.converters.*` | Uses Populators, handles collections |
| **Service** | `*.services.*` | Business logic, transaction boundaries |
| **DAO** | `*.daos.*` | Data access via FlexibleSearch |
| **Model** | `*Model` | Generated from items.xml, JPA-like entities |
| **Data** | `*Data` | DTOs for facade layer |

### Facade -> Service Boundary

**Facades:**
- Accept/return `*Data` objects (DTOs)
- Never expose `*Model` objects
- Orchestrate multiple services
- Handle conversions via Converters/Populators

**Services:**
- Work with `*Model` objects
- Contain business logic
- Manage transactions
- Can call other services

---

## The Populator Pattern

Hybris's signature pattern for data transformation.

### Structure

```java
public class ProductBasicPopulator implements Populator<ProductModel, ProductData> {
    @Override
    public void populate(ProductModel source, ProductData target) {
        target.setCode(source.getCode());
        target.setName(source.getName());
        // ... more field mappings
    }
}
```

### Converter + Populators

Converters use multiple populators:

```xml
<bean id="productConverter" parent="abstractPopulatingConverter">
    <property name="targetClass" value="...ProductData"/>
    <property name="populators">
        <list>
            <ref bean="productBasicPopulator"/>
            <ref bean="productPricePopulator"/>
            <ref bean="productStockPopulator"/>
            <!-- Custom populator added here -->
            <ref bean="customProductPopulator"/>
        </list>
    </property>
</bean>
```

### Adding Custom Data

1. **Extend the Data class** or use existing fields
2. **Create a Populator** that sets your custom fields
3. **Add to converter's populator list** via Spring XML merge

---

## Strategy Pattern in Hybris

Used extensively for extensible behavior.

### Common Strategy Interfaces

| Interface | Purpose |
|-----------|---------|
| `CommerceAddToCartStrategy` | Add-to-cart behavior |
| `CommerceCartCalculationStrategy` | Cart calculation |
| `DeliveryModeSelectionStrategy` | Delivery mode selection |
| `FindPriceStrategy` | Price lookup |
| `CommercePlaceOrderStrategy` | Order placement |

### Strategy Registration

```xml
<bean id="customPriceStrategy" class="com.mycompany.strategies.CustomPriceStrategy"/>

<!-- Add to strategy list -->
<bean id="findPriceStrategyList" class="java.util.ArrayList">
    <constructor-arg>
        <list>
            <ref bean="defaultFindPriceStrategy"/>
            <ref bean="customPriceStrategy"/>
        </list>
    </constructor-arg>
</bean>
```

### Strategy Selection

Strategies often have `supportsX()` methods:

```java
public interface FindPriceStrategy {
    boolean supports(ProductModel product);
    PriceValue findPrice(ProductModel product);
}
```

The first strategy returning `true` from `supports()` handles the request.

---

## Interceptors

Model lifecycle hooks.

### Types

| Type | When Called |
|------|-------------|
| `LoadInterceptor` | After model loaded from DB |
| `InitDefaultsInterceptor` | When new model created |
| `PrepareInterceptor` | Before save, can modify |
| `ValidateInterceptor` | Before save, validation |
| `RemoveInterceptor` | Before delete |

### Registration

```xml
<bean id="customProductInterceptor" class="com.mycompany.interceptors.CustomProductInterceptor"/>

<bean id="customProductInterceptorMapping"
      class="de.hybris.platform.servicelayer.interceptor.impl.InterceptorMapping">
    <property name="interceptor" ref="customProductInterceptor"/>
    <property name="typeCode" value="Product"/>
</bean>
```

---

## Hooks

Event-driven extension points.

### Common Hooks

| Hook | Purpose |
|------|---------|
| `CommerceCartHook` | Before/after cart operations |
| `CommercePlaceOrderHook` | Before/after order placement |
| `CommerceCloneAbstractOrderHook` | During order cloning |

### Hook Registration

```xml
<bean id="customCartHook" class="com.mycompany.hooks.CustomCartHook"/>

<bean id="commerceCartHooks" class="java.util.ArrayList">
    <constructor-arg>
        <list merge="true">
            <ref bean="customCartHook"/>
        </list>
    </constructor-arg>
</bean>
```

---

## How to Trace a Bug

### 1. Start from the Symptom

- **UI issue?** -> Start at Controller/Tag
- **Data wrong?** -> Start at Populator
- **Business logic?** -> Start at Service
- **Calculation wrong?** -> Start at Strategy

### 2. Find the Entry Point

```bash
# Find controller handling the URL
grep -r "@RequestMapping.*yourPath" custom/

# Find facade method
grep -r "methodName" custom/**/*Facade*.java

# Find service
grep -r "methodName" custom/**/*Service*.java
```

### 3. Trace the Bean Wiring

```bash
# Find all Spring XML configurations
find custom/ -name "*-spring.xml"

# Find bean definition
grep -r "beanName" custom/**/*-spring.xml

# Find alias overrides
grep -r "alias.*beanName" custom/**/*-spring.xml
```

### 4. Check Extension Load Order

`localextensions.xml` determines which extension's beans win:
- Later extensions override earlier ones
- Custom extensions typically load after platform

### 5. Check for Interceptors

If data is being modified unexpectedly:
```bash
grep -r "InterceptorMapping" custom/**/*-spring.xml
grep -r "typeCode.*YourType" custom/**/*-spring.xml
```

---

## Common Pitfalls

### 1. Alias Not Applied
- Extension not in `localextensions.xml`
- Extension loads before the one it's trying to override
- Typo in alias name

### 2. Populator Not Called
- Not added to converter's populator list
- `merge="true"` missing when extending parent bean

### 3. Strategy Not Used
- `supports()` returns false
- Strategy not in the strategy list
- Another strategy handles it first

### 4. Interceptor Ignored
- TypeCode mismatch (case-sensitive!)
- InterceptorMapping not registered
- Interceptor order matters for PrepareInterceptor

### 5. Transaction Issues
- Service method not `@Transactional`
- Calling `modelService.save()` outside transaction
- Lazy loading exception (session closed)

---

## Quick Reference: Where to Look

| Looking for... | Check... |
|----------------|----------|
| Bean override | `*-spring.xml` for alias |
| Added behavior | `*-spring.xml` for list merge |
| Data transformation | `*Populator.java` |
| Business logic | `*Service.java` or `*Facade.java` |
| Model changes | `*-items.xml` for type definition |
| Lifecycle hooks | `*Interceptor.java` + mapping |
| Extension point | `*Hook.java` or `*Strategy.java` |
