# Blockchain architecture

ChainProof abstracts the ledger behind `BlockchainService`. Domain services request immutable
records without knowing whether they are written to the built-in simulated chain or Hyperledger
Fabric.

## Modes

`BLOCKCHAIN_MODE` selects the adapter:

- `simulated` (default): a development ledger persisted in `blockchain_transactions`. It is
  explicitly labelled as simulated everywhere in the UI and API.
- `fabric`: `FabricLedgerAdapter` uses the Fabric Gateway SDK to submit/evaluate the Go chaincode.
  It never reports a fake commit; failures raise `LedgerException`.

## Simulated hash chain

Each recorded transaction stores:

- `tx_id` — `SIM-<blockNumber>-<random>` for simulated records
- `payload` and `payload_hash` — SHA-256 of the canonical payload
- `previous_hash` — hash of the previous transaction
- `transaction_hash` — SHA-256 over `previousHash|payloadHash|txId|blockNumber`
- `block_number`, `network`, `channel_name`, `simulated=true`, timestamps and status

`GET /api/blockchain/integrity` recomputes the chain and reports `intact` plus any issues.
Because the chain is append-only and each hash includes its predecessor, editing an earlier
transaction or payload invalidates all later links.

> The simulated chain is a development and demonstration mechanism, not a distributed consensus
> ledger. It provides tamper-evidence and deterministic verification but not Byzantine fault
> tolerance.

## Fabric mode

`FabricLedgerAdapter`:

1. Builds a gRPC channel to the peer from the configured TLS certificate.
2. Creates a Gateway identity from the X.509 certificate/private key and MSP ID.
3. Gets the configured channel and chaincode, then:
   - `REGISTER_PRODUCT` → `RegisterProduct(json)`
   - `RECORD_SUPPLY_CHAIN_EVENT` → `RecordSupplyChainEvent(json)`
   - `TRANSFER_CUSTODY` → `TransferCustody(json)`
   - public verification → `VerifyProduct(productPublicId)`
4. Uses `submitTransaction` for mutations and `evaluateTransaction` for queries.
5. Persists the returned Fabric transaction ID and marks the mirror row `CONFIRMED`.

If the gateway is unreachable or identity material is missing, the adapter throws; it does not
fall back to simulation. This preserves the meaning of `CONFIRMED` versus `SIMULATED`.

## Transaction lifecycle

1. Domain service validates business rules.
2. `BlockchainService.record(...)` asks the active adapter to write.
3. The returned receipt is stored in `blockchain_transactions` with status:
   - `SIMULATED` — hash-chained dev record
   - `CONFIRMED` — committed by Fabric
   - `PENDING` / `FAILED` — transient or error states
4. The domain row stores the ledger transaction FK / `blockchain_tx_id`.
5. `GET /api/blockchain/transactions/{txId}/verify` recomputes payload/chain hashes (simulated)
   or reports the Fabric record.

## Product history

`GET /api/blockchain/products/{publicId}/history` returns ledger entries for a product. The public
verification response also includes a summarized ledger block (transaction count, latest tx ID,
network, history-verified flag) without exposing confidential data.

## Operational guidance

- Keep `BLOCKCHAIN_MODE=simulated` for local development and demos.
- Set a production `JWT_SECRET` and Fabric identity paths via environment variables, never in git.
- Back up PostgreSQL; Fabric state lives in the network's peer/orderer volumes.
- Use `GET /api/blockchain/integrity` and the System page as a health signal.
