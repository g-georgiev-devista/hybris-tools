# Common OOTB Hybris Classes Reference

Quick reference for frequently extended/used platform classes and their locations.

## Important: Class File Locations

In standard Hybris installations, OOTB classes are **compiled to `classes/` directories**, NOT packaged in JARs. Always use `find` to locate `.class` files, then use `mcp__javaDecompiler__decompile-from-path`.

```bash
# Find any class
find /path/to/project -name "ClassName.class" 2>/dev/null
```

## Services (de.hybris.platform.servicelayer.*)

### Base Service Classes
| Class | Package | Location |
|-------|---------|----------|
| `AbstractBusinessService` | `de.hybris.platform.servicelayer.internal.service` | `bin/platform/ext/core/classes/` |
| `DefaultModelService` | `de.hybris.platform.servicelayer.model.impl` | `bin/platform/ext/core/classes/` |

### Cart & Order Services
| Class | Package | Location |
|-------|---------|----------|
| `DefaultCartFactory` | `de.hybris.platform.order.impl` | `bin/platform/ext/platformservices/classes/` |
| `DefaultCartService` | `de.hybris.platform.order.impl` | `bin/platform/ext/platformservices/classes/` |
| `DefaultOrderService` | `de.hybris.platform.order.impl` | `bin/platform/ext/platformservices/classes/` |
| `DefaultCalculationService` | `de.hybris.platform.order.impl` | `bin/platform/ext/platformservices/classes/` |
| `DefaultCommerceCartService` | `de.hybris.platform.commerceservices.order.impl` | `bin/modules/commerce-services/commerceservices/classes/` |

### Product & Catalog Services
| Class | Package | Location |
|-------|---------|----------|
| `DefaultProductService` | `de.hybris.platform.product.impl` | `bin/platform/ext/platformservices/classes/` |
| `DefaultCatalogVersionService` | `de.hybris.platform.catalog.impl` | `bin/platform/ext/catalog/classes/` |
| `DefaultCatalogService` | `de.hybris.platform.catalog.impl` | `bin/platform/ext/catalog/classes/` |

### Customer & User Services
| Class | Package | Location |
|-------|---------|----------|
| `DefaultUserService` | `de.hybris.platform.servicelayer.user.impl` | `bin/platform/ext/core/classes/` |
| `DefaultCustomerAccountService` | `de.hybris.platform.commerceservices.customer.impl` | `bin/modules/commerce-services/commerceservices/classes/` |

### B2B Services
| Class | Package | Location |
|-------|---------|----------|
| `DefaultB2BUnitService` | `de.hybris.platform.b2b.services.impl` | `bin/modules/b2b-commerce/b2bcommerce/classes/` |
| `DefaultB2BCustomerService` | `de.hybris.platform.b2b.services.impl` | `bin/modules/b2b-commerce/b2bcommerce/classes/` |
| `DefaultB2BOrderService` | `de.hybris.platform.b2b.services.impl` | `bin/modules/b2b-commerce/b2bcommerce/classes/` |
| `B2BCartFactory` | `de.hybris.platform.b2b.order.impl` | `bin/modules/b2b-commerce/b2bcommerce/classes/` |

## Facades (de.hybris.platform.*facades.*)

| Class | Package | Location |
|-------|---------|----------|
| `DefaultCartFacade` | `de.hybris.platform.commercefacades.order.impl` | `bin/modules/commerce-services/commercefacades/classes/` |
| `DefaultProductFacade` | `de.hybris.platform.commercefacades.product.impl` | `bin/modules/commerce-services/commercefacades/classes/` |
| `DefaultCheckoutFacade` | `de.hybris.platform.commercefacades.order.impl` | `bin/modules/commerce-services/commercefacades/classes/` |
| `DefaultCustomerFacade` | `de.hybris.platform.commercefacades.customer.impl` | `bin/modules/commerce-services/commercefacades/classes/` |

### B2B Accelerator Facades
| Class | Package | Location |
|-------|---------|----------|
| `DefaultCartFacade` (B2B) | `de.hybris.platform.b2bacceleratorfacades.order.impl` | `bin/modules/b2b-accelerator/b2bacceleratorfacades/classes/` |

## Populators (de.hybris.platform.*populators.*)

| Class | Purpose | Location |
|-------|---------|----------|
| `ProductBasicPopulator` | Basic product data | `bin/modules/commerce-services/commercefacades/classes/` |
| `ProductPricePopulator` | Price information | `bin/modules/commerce-services/commercefacades/classes/` |
| `CartPopulator` | Cart data | `bin/modules/commerce-services/commercefacades/classes/` |
| `OrderEntryPopulator` | Order entry data | `bin/modules/commerce-services/commercefacades/classes/` |

## Process Engine

| Class | Package | Location |
|-------|---------|----------|
| `AbstractAction` | `de.hybris.platform.processengine.action` | `bin/platform/ext/processing/classes/` |
| `AbstractSimpleDecisionAction` | `de.hybris.platform.processengine.action` | `bin/platform/ext/processing/classes/` |
| `AbstractProceduralAction` | `de.hybris.platform.processengine.action` | `bin/platform/ext/processing/classes/` |

## Interceptors

| Class | Package | Location |
|-------|---------|----------|
| `AbstractModelInterceptor` | `de.hybris.platform.servicelayer.interceptor.impl` | `bin/platform/ext/core/classes/` |
| `PrepareInterceptor` | `de.hybris.platform.servicelayer.interceptor` | `bin/platform/ext/core/classes/` (interface) |
| `ValidateInterceptor` | `de.hybris.platform.servicelayer.interceptor` | `bin/platform/ext/core/classes/` (interface) |

## DAOs

| Class | Package | Location |
|-------|---------|----------|
| `DefaultGenericDao` | `de.hybris.platform.servicelayer.internal.dao` | `bin/platform/ext/core/classes/` |
| `AbstractItemDao` | `de.hybris.platform.servicelayer.internal.dao` | `bin/platform/ext/core/classes/` |

## Class Location Shortcuts

```
PROJECT_ROOT/bin/
├── platform/
│   ├── ext/
│   │   ├── core/classes/              # servicelayer.*, core.*
│   │   ├── platformservices/classes/  # order.*, product.*
│   │   ├── catalog/classes/           # catalog.*
│   │   ├── processing/classes/        # processengine.*
│   │   ├── workflow/classes/          # workflow.*
│   │   ├── impex/classes/             # impex.*
│   │   └── commons/classes/           # commons.*
│   └── bootstrap/bin/models.jar       # Generated *Model classes
│
└── modules/
    ├── commerce-services/
    │   ├── commerceservices/classes/  # commerceservices.*
    │   └── commercefacades/classes/   # commercefacades.*
    ├── b2b-commerce/
    │   └── b2bcommerce/classes/       # b2b.*
    └── b2b-accelerator/
        └── b2bacceleratorfacades/classes/  # b2bacceleratorfacades.*
```

## Finding the Right Class File

If unsure which directory contains a class:

1. **Use find:**
   ```bash
   find /path/to/project -name "DefaultCartFactory.class" 2>/dev/null
   ```

2. **By package name pattern:**
   - `de.hybris.platform.order.*` -> `platformservices/classes/`
   - `de.hybris.platform.servicelayer.*` -> `core/classes/`
   - `de.hybris.platform.commerceservices.*` -> `commerceservices/classes/`
   - `de.hybris.platform.commercefacades.*` -> `commercefacades/classes/`
   - `de.hybris.platform.b2b.*` -> `b2bcommerce/classes/`

3. **For Model classes:** Check `platform/bootstrap/bin/models.jar` - these ARE in a JAR
