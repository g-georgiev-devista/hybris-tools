# JavaScript File Locations (Hybris Accelerator)

When modifying storefront JavaScript files in a Hybris Accelerator project, you must update **BOTH** locations:

| Purpose | Path Pattern |
|---------|--------------|
| **Source (ybase)** | `custom/[storefront]/web/webroot/WEB-INF/_ui-src/responsive/lib/ybase-0.1.0/js/` |
| **Deployed** | `custom/[storefront]/web/webroot/_ui/responsive/common/js/` |

Replace `[storefront]` with your storefront extension name (e.g., `mystorefront`, `b2bstorefront`).

## Why Both?

- **ybase** is the source that gets compiled during `ant all`
- **common/js** is what's deployed and runs immediately without rebuild

| If you only modify... | Result |
|-----------------------|--------|
| Deployed file only | Changes overwritten on next build |
| Source file only | Changes won't take effect until rebuild |
| **Both files** | Immediate effect + survives rebuild |

## ACC Autoload Pattern

Functions in `acc.*.js` files use the `_autoload` array for automatic initialization:

```javascript
_autoload: [
    "functionName",                                    // Always runs
    ["conditionalFunc", $(".selector").length > 0],   // Runs if condition true
    ["funcA", condition, "funcB"]                     // funcA if true, funcB if false
]
```

### How It Works

1. When the page loads, ACC iterates through `_autoload`
2. For each entry:
   - String: calls that function
   - Array with 2 elements: `[funcName, condition]` - calls func if condition is truthy
   - Array with 3 elements: `[funcA, condition, funcB]` - calls funcA if true, funcB if false

### Example

```javascript
ACC.product = {
    _autoload: [
        "bindProductActions",                           // Always run
        ["initGallery", $(".product-gallery").length],  // Only if gallery exists
        ["initQuickView", ACC.config.quickViewEnabled, "initDetailView"]  // Conditional
    ],

    bindProductActions: function() {
        // Always executed
    },

    initGallery: function() {
        // Only if .product-gallery exists on page
    },

    initQuickView: function() {
        // If quickViewEnabled is true
    },

    initDetailView: function() {
        // If quickViewEnabled is false
    }
};
```

## Common JS Files

| File | Purpose |
|------|---------|
| `acc.common.js` | Shared utilities |
| `acc.product.js` | Product page functionality |
| `acc.cart.js` | Cart operations |
| `acc.checkout.js` | Checkout flow |
| `acc.address.js` | Address management |
