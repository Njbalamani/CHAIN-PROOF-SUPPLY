# Chaincode documentation

The Go chaincode lives in `chaincode/` (`go.mod`, `main.go`, `contract.go`) and targets the
Hyperledger Fabric contract API. It compiles against the Fabric Go shim/contract packages.

> The Go toolchain was not available in the development environment used to build this repository,
> so the chaincode has not been compiled here. Review and run `go build`/`go test` with Go 1.21+
> before deploying.

## Contract

`main.go` registers `SmartContract` (in `contract.go`) as the `chainproof` contract. World-state
keys are namespaced:

| Prefix | Key format | Value |
| --- | --- | --- |
| `PRODUCT_` | `PRODUCT_<publicId>` | Product JSON (name, sku, manufacturer, status, current stage, timestamps) |
| `EVENT_` | `EVENT_<publicId>_<sequence>` | Supply chain event JSON |
| `CUSTODY_` | `CUSTODY_<publicId>_<sequence>` | Custody transfer JSON |

## Transactions

Mutating functions accept **one JSON string argument** (the Fabric Gateway adapter serializes the
request). Read functions accept an ID string.

### `RegisterProduct(payload string)`

Creates or updates the product key. Rejects an empty `publicId`. Initializes status and
`currentStage`, records registration metadata and emits a `ProductRegistered` event.

### `RecordSupplyChainEvent(payload string)`

Appends an event:
- validates product existence and an integer `sequenceNumber` greater than the last event
- requires a non-empty `stage`
- stores `EVENT_<publicId>_<sequence>` and updates the product's current stage
- emits `SupplyChainEventRecorded`

### `TransferCustody(payload string)`

Appends a custody transfer:
- validates product existence and a destination organization
- checks custody continuity against the product's current custodian (when present)
- updates the product's current custodian
- stores `CUSTODY_<publicId>_<sequence>` and emits `CustodyTransferred`

### `VerifyProduct(productPublicId string)`

Returns a verification view: product existence, status, current stage, event count, custody count
and the latest event. Used for ledger-backed public verification.

### `GetProductHistory(productPublicId string)`

Range-queries `EVENT_` keys for the product, returns events ordered by sequence, and reports the
history length and current product state.

### `GetProduct(productPublicId string)`

Returns the raw product record.

## Validation and errors

- Missing product → `PRODUCT_NOT_FOUND`
- Missing/invalid payload → `INVALID_PAYLOAD`
- Duplicate/invalid sequence → described error
- Custody mismatch → `CUSTODY_CONTINUITY_VIOLATION`

The backend maps these into `LedgerException` and surfaces a controlled API error; it never marks a
failed Fabric transaction as confirmed.

## Events

`ProductRegistered`, `SupplyChainEventRecorded`, `CustodyTransferred` — useful for off-chain
listeners/analytics. The backend currently polls/evaluates state rather than subscribing.

## Packaging

See `fabric/README.md` and `fabric/scripts/package-chaincode.ps1`. Typical lifecycle:

```bash
peer lifecycle chaincode package chainproof.tar.gz --path ./chaincode --lang golang --label chainproof_1.0
# install, approveformyorg, commit
```

## Testing recommendations

- Unit-test pure helpers (key builders, validation) with the Fabric mock shim.
- Integration-test against `fabric-samples/test-network` using the lifecycle above.
- Verify that replaying the same custody transfer twice fails the continuity check.
- Assert event ordering via `GetProductHistory`.
