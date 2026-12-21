import json
from pathlib import Path
from jsonschema import validators, FormatChecker

ROOT = Path(__file__).resolve().parent
SCHEMAS = ROOT / "schemas"
EXAMPLES = ROOT / "examples"

EXAMPLE_SCHEMA_MAP = {
    "normal-payment.json": "transaction-raw.schema.json",
    "payflow-transfer-unknown-country.json": "transaction-raw.schema.json",
    "ingestion-error-event.json": "error.schema.json",
    "high-value-risky-transfer.json": "transaction-raw.schema.json",
    "velocity-burst.json": "transaction-raw.schema.json",
    "rules-evaluated.json": "rules-evaluated.schema.json",
    "decision-event.json": "decision.schema.json",
    "alert-event.json": "alert.schema.json",
    "error-event.json": "error.schema.json",
}

failed = False
format_checker = FormatChecker()

print("===== CHECK ALL SCHEMA DEFINITIONS =====")

for schema_path in sorted(SCHEMAS.glob("*.schema.json")):
    with schema_path.open(encoding="utf-8-sig") as file:
        schema = json.load(file)

    validator_class = validators.validator_for(schema)
    validator_class.check_schema(schema)
    print(f"VALID SCHEMA: {schema_path.name}")

print("\n===== VALIDATE ALL EVENT EXAMPLES =====")

for example_name, schema_name in EXAMPLE_SCHEMA_MAP.items():
    example_path = EXAMPLES / example_name
    schema_path = SCHEMAS / schema_name

    if not example_path.exists():
        failed = True
        print(f"MISSING EXAMPLE: {example_name}")
        continue

    if not schema_path.exists():
        failed = True
        print(f"MISSING SCHEMA: {schema_name}")
        continue

    with schema_path.open(encoding="utf-8-sig") as file:
        schema = json.load(file)

    validator_class = validators.validator_for(schema)
    validator = validator_class(
        schema,
        format_checker=format_checker
    )

    with example_path.open(encoding="utf-8-sig") as file:
        data = json.load(file)

    events = data if isinstance(data, list) else [data]

    for index, event in enumerate(events, start=1):
        errors = sorted(
            validator.iter_errors(event),
            key=lambda error: str(list(error.path))
        )

        if errors:
            failed = True
            print(f"INVALID: {example_name}, item {index}")

            for error in errors:
                location = ".".join(map(str, error.path)) or "<root>"
                print(f"  {location}: {error.message}")
        else:
            print(f"VALID: {example_name}, item {index}")

if failed:
    raise SystemExit("\nContract validation FAILED.")

print("\nAll schemas and event examples passed validation.")
