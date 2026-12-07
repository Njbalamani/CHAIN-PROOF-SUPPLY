package main

import (
	"log"

	"github.com/hyperledger/fabric-contract-api-go/contractapi"
)

func main() {
	cc, err := contractapi.NewChaincode(&ChainProofContract{})
	if err != nil {
		log.Panicf("failed to create ChainProof chaincode: %v", err)
	}
	if err := cc.Start(); err != nil {
		log.Panicf("failed to start ChainProof chaincode: %v", err)
	}
}
