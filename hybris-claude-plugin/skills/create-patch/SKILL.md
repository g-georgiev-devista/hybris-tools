---
description: Use this skill when creating Hybris patches for data migration, configuration changes, or ImpEx imports
---

# Creating Hybris Patches

This skill guides you through creating patches in a Hybris patches extension.

## Patch Architecture Overview

Hybris patches typically follow this architecture:

```
AbstractReleasePatch (custom base class)
├── Extends: de.hybris.platform.patches.AbstractPatch (platform)
├── Implements: ReleasePatch (custom interface)
└── SimpleReleasePatch (custom interface with default empty implementations)
    └── Patch_TICKET_XXX_description (actual patch classes)
```

**Note:** Your project may have a different patch architecture. Check existing patches to understand the structure.

## Step-by-Step Process

### 1. Find the Patches Extension

Look for an extension named `*patches*` in the `custom/` directory:
```bash
find custom/ -type d -name "*patches*" -maxdepth 1
```

### 2. Examine Existing Patches

Before creating a new patch, examine existing ones to understand:
- Package structure
- Naming conventions
- Base classes used
- Registration method (Spring XML or annotations)

```bash
find custom/*patches*/src -name "Patch_*.java" | head -5
```

### 3. Create the Java Class

**Location:** `custom/[patchesextension]/src/com/[company]/patches/release/patch/`

**Filename:** `Patch_[TICKET]_[XXX]_description.java`

Replace:
- `[TICKET]` with ticket prefix (e.g., JIRA, HEI, B2BS)
- `[XXX]` with ticket number
- `description` with a short snake_case description

### 4. Create the Patch Folder

**Location:** `custom/[patchesextension]/resources/[patchesextension]/releases/[releaseFolder]/`

**Structure:**
```
patch_[TICKET]_[XXX]_description/
├── global/                    # Global (non-country-specific) data
│   ├── file1.impex
│   └── file2.impex
└── countries/                 # Country-specific data (if needed)
    ├── US/
    │   └── file.impex
    └── CA/
        └── file.impex
```

### 5. Register the Spring Bean

**CRITICAL**: This step is REQUIRED - patches will NOT execute without bean registration!

**Location:** `custom/[patchesextension]/resources/[patchesextension]-spring.xml`

Add:
```xml
<bean class="com.[company].patches.release.patch.Patch_[TICKET]_[XXX]_description" parent="abstractReleasePatch"/>
```

## Java Patch Template

```java
package com.yourcompany.patches.release.patch;

import com.yourcompany.patches.release.AbstractReleasePatch;
import com.yourcompany.patches.release.SimpleReleasePatch;
import com.yourcompany.patches.structure.Release;
import com.yourcompany.patches.structure.StructureState;
import de.hybris.platform.patches.organisation.ImportLanguage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

/**
 * Patch for TICKET-XXX: [Brief description of what this patch does]
 */
public class Patch_TICKET_XXX_description extends AbstractReleasePatch implements SimpleReleasePatch {

    private static final Logger LOG = LoggerFactory.getLogger(Patch_TICKET_XXX_description.class);

    public Patch_TICKET_XXX_description() {
        // Parameters: patchId, patchName, release, structureState
        super("TICKET_XXX", "TICKET_XXX_description", Release.R1, StructureState.V1);
    }

    @Override
    public void createGlobalData(Set<ImportLanguage> languages, boolean updateLanguagesOnly) {
        LOG.info("Patch TICKET_XXX_description started");

        // Import ImpEx file(s)
        importGlobalData("patch_TICKET_XXX_description.impex", languages, updateLanguagesOnly);

        // Or execute Groovy script
        // executeGlobalGroovyFile("TICKET_XXX_script.groovy");

        LOG.info("Patch TICKET_XXX_description finished");
    }

    // Uncomment if you need country-specific data
    // @Override
    // public void createCountryData(ImportLanguage country) {
    //     LOG.info("Patch TICKET_XXX_description country data for {} started", country);
    //     importCountryData("patch_TICKET_XXX_country_data.impex", country);
    //     LOG.info("Patch TICKET_XXX_description country data for {} finished", country);
    // }
}
```

## Available Methods

| Method | Purpose |
|--------|---------|
| `importGlobalData(filename, languages, updateLanguagesOnly)` | Import global ImpEx |
| `importCountryData(filename, country)` | Import country-specific ImpEx |
| `executeGlobalGroovyFile(filename)` | Execute Groovy script |

## Common Patterns

### Simple ImpEx Import
```java
@Override
public void createGlobalData(Set<ImportLanguage> languages, boolean updateLanguagesOnly) {
    LOG.info("Patch TICKET_XXX started");
    importGlobalData("patch_TICKET_XXX_data.impex", languages, updateLanguagesOnly);
    LOG.info("Patch TICKET_XXX finished");
}
```

### Multiple ImpEx Files
```java
@Override
public void createGlobalData(Set<ImportLanguage> languages, boolean updateLanguagesOnly) {
    importGlobalData("patch_TICKET_XXX_integration_object.impex", languages, updateLanguagesOnly);
    importGlobalData("patch_TICKET_XXX_configuration.impex", languages, updateLanguagesOnly);
    importGlobalData("patch_TICKET_XXX_destinations.impex", languages, updateLanguagesOnly);
}
```

### Groovy Script Execution
```java
@Override
public void createGlobalData(Set<ImportLanguage> languages, boolean updateLanguagesOnly) {
    executeGlobalGroovyFile("TICKET_XXX_data_migration.groovy");
}
```

## ImpEx Template

```impex
# Patch TICKET-XXX: [Description]
# This file should be placed in:
# custom/[patchesextension]/resources/[patchesextension]/releases/[release]/patch_TICKET_XXX_description/global/

# Common ImpEx patterns:

# INSERT_UPDATE - Insert if not exists, update if exists
INSERT_UPDATE SomeType; code[unique=true]; attribute1; attribute2
; CODE001 ; value1 ; value2

# INSERT - Only insert, fail if exists
INSERT SomeType; code[unique=true]; attribute1
; CODE002 ; value1

# UPDATE - Only update existing records
UPDATE SomeType; code[unique=true]; attribute1
; CODE001 ; newValue

# REMOVE - Delete records
REMOVE SomeType; code[unique=true]
; CODE003

# Reference another item
INSERT_UPDATE SomeType; code[unique=true]; reference(code)
; CODE004 ; REFERENCED_CODE

# Multi-value reference (collection)
INSERT_UPDATE SomeType; code[unique=true]; references(code)
; CODE005 ; REF1,REF2,REF3

# Localized attribute
INSERT_UPDATE SomeType; code[unique=true]; name[lang=en]; name[lang=fr]
; CODE006 ; English Name ; French Name
```

## Spring Bean Template

```xml
<!-- Add this bean definition to custom/[patchesextension]/resources/[patchesextension]-spring.xml -->
<!-- Place it within the existing <beans> element, typically near other patch beans -->

<bean class="com.yourcompany.patches.release.patch.Patch_TICKET_XXX_description" parent="abstractReleasePatch"/>
```

## Checklist

- [ ] Java class created with correct package and naming
- [ ] Constructor calls `super()` with correct parameters
- [ ] `createGlobalData()` or `createCountryData()` overridden
- [ ] Patch folder created with correct structure
- [ ] ImpEx files placed in `global/` or `countries/XX/`
- [ ] **Spring bean registered in [patchesextension]-spring.xml**
