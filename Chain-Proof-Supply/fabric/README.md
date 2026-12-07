# Hyperledger Fabric integration

ChainProof runs in **simulated** ledger mode by default. In this mode every mutation is written to
a local, explicitly-labelled SHA-256 hash chain for development and demonstration. Set
`BLOCKCHAIN_MODE=fabric` to route mutations through the Fabric Gateway adapter.

The adapter (`backend/.../blockchain/FabricLedgerAdapter.java`) never fakes a commit: if the
gateway, identity material or peer is unavailable it throws `LedgerException`.

## Prerequisites

- Hyperledger Fabric 2.5+ `test-network` (or a production network) running
- Fabric peer binaries and `configtxgen` on `PATH`
- Docker with the Fabric peer/orderer images
- Fabric Gateway identity: MSP ID, X.509 certificate, private key, TLS CA certificate

## 1. Start the test network

```bash
cd fabric-samples/test-network
./network.sh up createChannel -c chainproofchannel -ca
```

## 2. Package and install the chaincode

The Go chaincode lives in `chaincode/`. From the repository root:

```powershell
./fabric/scripts/package-chaincode.ps1 -Channel chainproofchannel -Chaincode chainproof
```

Or manually:

```bash
peer lifecycle chaincode package chainproof.tar.gz \
  --path ./chaincode --lang golang --label chainproof_1.0
```

Install on both peers, approve the definition for Org1 (and Org2 if used), then commit:

```bash
peer lifecycle chaincode install chainproof.tar.gz
peer lifecycle chaincode queryinstalled
peer lifecycle chaincode approveformyorg -o localhost:7050 --ordererTLSHostnameOverride orderer.example.com \
  --channelID chainproofchannel --name chainproof --version 1.0 --sequence 1 \
  --tls --cafile $ORDERER_CA --package-id <PACKAGE_ID>
peer lifecycle chaincode commit -o localhost:7050 --ordererTLSHostnameOverride orderer.example.com \
  --channelID chainproofchannel --name chainproof --version 1.0 --sequence 1 \
  --tls --cafile $ORDERER_CA --peerAddresses localhost:7051 --tlsRootCertFiles $PEER0_ORG1_CA
```

## 3. Configure the backend

Copy `.env.example` to `.env` and set:

```text
BLOCKCHAIN_MODE=fabric
FABRIC_MSP_ID=Org1MSP
FABRIC_CHANNEL=chainproofchannel
FABRIC_CHAINCODE=chainproof
FABRIC_PEER_ENDPOINT=localhost:7051
FABRIC_PEER_HOST_OVERRIDE=peer0.org1.example.com
FABRIC_TLS_CERT_PATH=C:/fabric/crypto/peers/peer0.org1.example.com/tls/ca.crt
FABRIC_CERT_PATH=C:/fabric/crypto/users/User1@org1.example.com/msp/signcerts/cert.pem
FABRIC_KEY_PATH=C:/fabric/crypto/users/User1@org1.example.com/msp/keystore/key.pem
```

Restart the backend. `GET /api/blockchain/info` should report `mode: fabric`, `simulated: false`.
The QR/public verification endpoint and the explorer will show committed Fabric transaction IDs.

## Connection profile

`network-config/connection-org1.example.yaml` documents the peer/orderer endpoints and identity
material expected by a typical Org1 deployment. Adjust hosts, ports and certificate paths to your
network and use it as the basis for a Fabric Gateway connection profile.

## Notes

- The Go chaincode has not been compiled in this repository environment because the Go toolchain
  is not installed. Review `chaincode/contract.go` and run `go test`/`go build` in a Go 1.21+
  environment before production use.
- Chaincode mutating functions accept a single JSON string argument; read functions accept IDs.
- Keys: `PRODUCT_<publicId>`, `EVENT_<publicId>_<sequence>`, `CUSTODY_<publicId>_<sequence>`.
