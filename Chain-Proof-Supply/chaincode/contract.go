package main

import (
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"strings"

	"github.com/hyperledger/fabric-contract-api-go/contractapi"
)

const (
	productPrefix = "PRODUCT_"
	eventPrefix   = "EVENT_"
	custodyPrefix = "CUSTODY_"
)

// ChainProofContract implements the supply chain traceability chaincode.
// Every mutating function accepts a single JSON string so the Spring Boot
// backend can submit the same serialized payload it records off-chain.
type ChainProofContract struct {
	contractapi.Contract
}

// Product is the on-ledger product record.
type Product struct {
	ProductID          string `json:"productId"`
	SKU                string `json:"sku"`
	Name               string `json:"name"`
	ManufacturerID     int64  `json:"manufacturerId"`
	ManufacturerName   string `json:"manufacturerName"`
	CurrentCustodianID int64  `json:"currentCustodianId"`
	CurrentStage       string `json:"currentStage"`
	CustodyCount       int    `json:"custodyCount"`
	RegisteredAt       string `json:"registeredAt"`
	UpdatedAt          string `json:"updatedAt"`
	TxID               string `json:"txId"`
}

// SupplyChainEvent is an immutable lifecycle event for a product.
type SupplyChainEvent struct {
	ProductID        string `json:"productId"`
	BatchCode        string `json:"batchCode,omitempty"`
	Stage            string `json:"stage"`
	Sequence         int    `json:"sequence"`
	PreviousLocation string `json:"previousLocation"`
	NewLocation      string `json:"newLocation"`
	ResponsibleOrgID int64  `json:"responsibleOrgId"`
	EventTimestamp   string `json:"eventTimestamp"`
	Metadata         string `json:"metadata,omitempty"`
	TxID             string `json:"txId"`
}

// CustodyTransfer records a change of physical custody.
type CustodyTransfer struct {
	ProductID          string `json:"productId"`
	FromOrganizationID int64  `json:"fromOrganizationId"`
	ToOrganizationID   int64  `json:"toOrganizationId"`
	TransferredAt      string `json:"transferredAt"`
	Sequence           int    `json:"sequence"`
	TxID               string `json:"txId"`
}

type registration struct {
	ProductID        string `json:"productId"`
	SKU              string `json:"sku"`
	Name             string `json:"name"`
	ManufacturerID   int64  `json:"manufacturerId"`
	ManufacturerName string `json:"manufacturerName"`
	RegisteredAt     string `json:"registeredAt"`
}

type verificationResult struct {
	ProductExists       bool   `json:"productExists"`
	HistoryIntact       bool   `json:"historyIntact"`
	TransactionCount    int    `json:"transactionCount"`
	LatestTransactionID string `json:"latestTransactionId,omitempty"`
	HistoryHash         string `json:"historyHash,omitempty"`
	Message             string `json:"message"`
}

type productHistory struct {
	Product          *Product          `json:"product"`
	Events           []SupplyChainEvent `json:"events"`
	CustodyTransfers []CustodyTransfer `json:"custodyTransfers"`
	TransactionCount int               `json:"transactionCount"`
	HistoryIntact    bool              `json:"historyIntact"`
	HistoryHash      string            `json:"historyHash"`
}

// RegisterProduct stores a new product on the ledger.
func (c *ChainProofContract) RegisterProduct(ctx contractapi.TransactionContextInterface,
	payloadJSON string) (string, error) {
	var in registration
	if err := json.Unmarshal([]byte(payloadJSON), &in); err != nil {
		return "", fmt.Errorf("invalid registration payload: %w", err)
	}
	if strings.TrimSpace(in.ProductID) == "" {
		return "", fmt.Errorf("productId is required")
	}
	if strings.TrimSpace(in.Name) == "" {
		return "", fmt.Errorf("name is required")
	}
	key := productKey(in.ProductID)
	existing, err := ctx.GetStub().GetState(key)
	if err != nil {
		return "", fmt.Errorf("failed to read product: %w", err)
	}
	if existing != nil {
		return "", fmt.Errorf("product %s is already registered on the ledger", in.ProductID)
	}
	product := Product{
		ProductID:          in.ProductID,
		SKU:                in.SKU,
		Name:               in.Name,
		ManufacturerID:     in.ManufacturerID,
		ManufacturerName:   in.ManufacturerName,
		CurrentCustodianID: in.ManufacturerID,
		CurrentStage:       "",
		CustodyCount:       0,
		RegisteredAt:       in.RegisteredAt,
		UpdatedAt:          in.RegisteredAt,
		TxID:               ctx.GetStub().GetTxID(),
	}
	bytes, err := json.Marshal(product)
	if err != nil {
		return "", err
	}
	if err := ctx.GetStub().PutState(key, bytes); err != nil {
		return "", fmt.Errorf("failed to store product: %w", err)
	}
	if err := ctx.GetStub().SetEvent("ProductRegistered", bytes); err != nil {
		return "", fmt.Errorf("failed to emit ProductRegistered event: %w", err)
	}
	return string(bytes), nil
}

// RecordSupplyChainEvent appends a lifecycle event.
func (c *ChainProofContract) RecordSupplyChainEvent(ctx contractapi.TransactionContextInterface,
	payloadJSON string) (string, error) {
	var event SupplyChainEvent
	if err := json.Unmarshal([]byte(payloadJSON), &event); err != nil {
		return "", fmt.Errorf("invalid event payload: %w", err)
	}
	if strings.TrimSpace(event.ProductID) == "" {
		return "", fmt.Errorf("productId is required")
	}
	if strings.TrimSpace(event.Stage) == "" {
		return "", fmt.Errorf("stage is required")
	}
	if event.Sequence <= 0 {
		return "", fmt.Errorf("sequence must be positive")
	}
	product, err := readProduct(ctx, event.ProductID)
	if err != nil {
		return "", err
	}
	if product == nil {
		return "", fmt.Errorf("product %s is not registered on the ledger", event.ProductID)
	}
	key := eventKey(event.ProductID, event.Sequence)
	existing, err := ctx.GetStub().GetState(key)
	if err != nil {
		return "", fmt.Errorf("failed to read event: %w", err)
	}
	if existing != nil {
		return "", fmt.Errorf("event %d already exists for product %s",
			event.Sequence, event.ProductID)
	}
	event.TxID = ctx.GetStub().GetTxID()
	eventBytes, err := json.Marshal(event)
	if err != nil {
		return "", err
	}
	if err := ctx.GetStub().PutState(key, eventBytes); err != nil {
		return "", fmt.Errorf("failed to store event: %w", err)
	}
	product.CurrentStage = event.Stage
	product.UpdatedAt = event.EventTimestamp
	if err := putProduct(ctx, product); err != nil {
		return "", err
	}
	if err := ctx.GetStub().SetEvent("SupplyChainEventRecorded", eventBytes); err != nil {
		return "", fmt.Errorf("failed to emit SupplyChainEventRecorded event: %w", err)
	}
	return string(eventBytes), nil
}

// TransferCustody transfers physical custody of a product.
func (c *ChainProofContract) TransferCustody(ctx contractapi.TransactionContextInterface,
	payloadJSON string) (string, error) {
	var transfer CustodyTransfer
	if err := json.Unmarshal([]byte(payloadJSON), &transfer); err != nil {
		return "", fmt.Errorf("invalid custody payload: %w", err)
	}
	if strings.TrimSpace(transfer.ProductID) == "" {
		return "", fmt.Errorf("productId is required")
	}
	if transfer.ToOrganizationID == 0 {
		return "", fmt.Errorf("toOrganizationId is required")
	}
	product, err := readProduct(ctx, transfer.ProductID)
	if err != nil {
		return "", err
	}
	if product == nil {
		return "", fmt.Errorf("product %s is not registered on the ledger", transfer.ProductID)
	}
	if product.CurrentCustodianID != 0 && transfer.FromOrganizationID != product.CurrentCustodianID {
		return "", fmt.Errorf("custody chain mismatch: current custodian is %d, not %d",
			product.CurrentCustodianID, transfer.FromOrganizationID)
	}
	if transfer.FromOrganizationID == transfer.ToOrganizationID {
		return "", fmt.Errorf("cannot transfer custody to the same organization")
	}
	transfer.Sequence = product.CustodyCount + 1
	transfer.TxID = ctx.GetStub().GetTxID()
	transferBytes, err := json.Marshal(transfer)
	if err != nil {
		return "", err
	}
	if err := ctx.GetStub().PutState(custodyKey(transfer.ProductID, transfer.Sequence),
		transferBytes); err != nil {
		return "", fmt.Errorf("failed to store custody transfer: %w", err)
	}
	product.CurrentCustodianID = transfer.ToOrganizationID
	product.CustodyCount = transfer.Sequence
	product.UpdatedAt = transfer.TransferredAt
	if err := putProduct(ctx, product); err != nil {
		return "", err
	}
	if err := ctx.GetStub().SetEvent("CustodyTransferred", transferBytes); err != nil {
		return "", fmt.Errorf("failed to emit CustodyTransferred event: %w", err)
	}
	return string(transferBytes), nil
}

// VerifyProduct verifies presence and internal integrity of a product history.
func (c *ChainProofContract) VerifyProduct(ctx contractapi.TransactionContextInterface,
	productID string) (string, error) {
	product, err := readProduct(ctx, productID)
	if err != nil {
		return "", err
	}
	if product == nil {
		return marshal(verificationResult{
			ProductExists: false,
			HistoryIntact: false,
			Message:       "Product not found on the ledger",
		})
	}
	events, err := readEvents(ctx, productID)
	if err != nil {
		return "", err
	}
	custody, err := readCustody(ctx, productID)
	if err != nil {
		return "", err
	}
	intact := true
	for i, event := range events {
		if event.Sequence != i+1 || strings.TrimSpace(event.Stage) == "" {
			intact = false
		}
	}
	if len(events) > 0 && product.CurrentStage != "" &&
		events[len(events)-1].Stage != product.CurrentStage {
		intact = false
	}
	if len(custody) > 0 {
		if product.ManufacturerID != 0 && custody[0].FromOrganizationID != product.ManufacturerID {
			intact = false
		}
		for i := 1; i < len(custody); i++ {
			if custody[i].FromOrganizationID != custody[i-1].ToOrganizationID {
				intact = false
			}
		}
		if custody[len(custody)-1].ToOrganizationID != product.CurrentCustodianID {
			intact = false
		}
	}
	latest := product.TxID
	if len(events) > 0 {
		latest = events[len(events)-1].TxID
	}
	message := "Product history verified on the Fabric ledger"
	if !intact {
		message = "Product history integrity check failed"
	}
	return marshal(verificationResult{
		ProductExists:       true,
		HistoryIntact:       intact,
		TransactionCount:    len(events) + len(custody) + 1,
		LatestTransactionID: latest,
		HistoryHash:         historyHash(events),
		Message:             message,
	})
}

// GetProductHistory returns the full on-ledger history for a product.
func (c *ChainProofContract) GetProductHistory(ctx contractapi.TransactionContextInterface,
	productID string) (string, error) {
	product, err := readProduct(ctx, productID)
	if err != nil {
		return "", err
	}
	if product == nil {
		return "", fmt.Errorf("product %s is not registered on the ledger", productID)
	}
	events, err := readEvents(ctx, productID)
	if err != nil {
		return "", err
	}
	custody, err := readCustody(ctx, productID)
	if err != nil {
		return "", err
	}
	verification, err := c.VerifyProduct(ctx, productID)
	if err != nil {
		return "", err
	}
	var result verificationResult
	if err := json.Unmarshal([]byte(verification), &result); err != nil {
		return "", err
	}
	return marshal(productHistory{
		Product:          product,
		Events:           events,
		CustodyTransfers: custody,
		TransactionCount: result.TransactionCount,
		HistoryIntact:    result.HistoryIntact,
		HistoryHash:      result.HistoryHash,
	})
}

// GetProduct returns a single product record.
func (c *ChainProofContract) GetProduct(ctx contractapi.TransactionContextInterface,
	productID string) (string, error) {
	product, err := readProduct(ctx, productID)
	if err != nil {
		return "", err
	}
	if product == nil {
		return "", fmt.Errorf("product %s is not registered on the ledger", productID)
	}
	return marshal(product)
}

func readProduct(ctx contractapi.TransactionContextInterface, productID string) (*Product, error) {
	bytes, err := ctx.GetStub().GetState(productKey(productID))
	if err != nil {
		return nil, fmt.Errorf("failed to read product: %w", err)
	}
	if bytes == nil {
		return nil, nil
	}
	var product Product
	if err := json.Unmarshal(bytes, &product); err != nil {
		return nil, fmt.Errorf("failed to decode product: %w", err)
	}
	return &product, nil
}

func putProduct(ctx contractapi.TransactionContextInterface, product *Product) error {
	bytes, err := json.Marshal(product)
	if err != nil {
		return err
	}
	if err := ctx.GetStub().PutState(productKey(product.ProductID), bytes); err != nil {
		return fmt.Errorf("failed to store product: %w", err)
	}
	return nil
}

func readEvents(ctx contractapi.TransactionContextInterface,
	productID string) ([]SupplyChainEvent, error) {
	iterator, err := ctx.GetStub().GetStateByRange(
		eventPrefix+productID+"_", eventPrefix+productID+"~")
	if err != nil {
		return nil, fmt.Errorf("failed to range events: %w", err)
	}
	defer iterator.Close()
	events := make([]SupplyChainEvent, 0)
	for iterator.HasNext() {
		kv, err := iterator.Next()
		if err != nil {
			return nil, fmt.Errorf("failed to iterate events: %w", err)
		}
		if kv == nil || kv.Value == nil {
			continue
		}
		var event SupplyChainEvent
		if err := json.Unmarshal(kv.Value, &event); err != nil {
			return nil, fmt.Errorf("failed to decode event: %w", err)
		}
		events = append(events, event)
	}
	return events, nil
}

func readCustody(ctx contractapi.TransactionContextInterface,
	productID string) ([]CustodyTransfer, error) {
	iterator, err := ctx.GetStub().GetStateByRange(
		custodyPrefix+productID+"_", custodyPrefix+productID+"~")
	if err != nil {
		return nil, fmt.Errorf("failed to range custody transfers: %w", err)
	}
	defer iterator.Close()
	transfers := make([]CustodyTransfer, 0)
	for iterator.HasNext() {
		kv, err := iterator.Next()
		if err != nil {
			return nil, fmt.Errorf("failed to iterate custody transfers: %w", err)
		}
		if kv == nil || kv.Value == nil {
			continue
		}
		var transfer CustodyTransfer
		if err := json.Unmarshal(kv.Value, &transfer); err != nil {
			return nil, fmt.Errorf("failed to decode custody transfer: %w", err)
		}
		transfers = append(transfers, transfer)
	}
	return transfers, nil
}

func historyHash(events []SupplyChainEvent) string {
	hash := sha256.New()
	for _, event := range events {
		bytes, err := json.Marshal(event)
		if err != nil {
			continue
		}
		hash.Write(bytes)
		hash.Write([]byte("|"))
	}
	return hex.EncodeToString(hash.Sum(nil))
}

func marshal(value interface{}) (string, error) {
	bytes, err := json.Marshal(value)
	if err != nil {
		return "", err
	}
	return string(bytes), nil
}

func productKey(productID string) string {
	return productPrefix + productID
}

func eventKey(productID string, sequence int) string {
	return fmt.Sprintf("%s%s_%08d", eventPrefix, productID, sequence)
}

func custodyKey(productID string, sequence int) string {
	return fmt.Sprintf("%s%s_%08d", custodyPrefix, productID, sequence)
}
