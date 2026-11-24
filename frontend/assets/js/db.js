/**
 * FinLogix — LocalStorage Mock Database Engine v2.0.0
 * Victory Sports Emporium — Single-Warehouse UUID Schema
 *
 * Full CRUD persistence aligned 1:1 with the PostgreSQL UUID schema defined in
 * docs/database-schema.md and seed_data.json v2.0.0.
 *
 * Key design contracts:
 *   - All PKs/FKs are UUIDs (string format "xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx").
 *   - Human-readable display codes (SPT-BAT-KW01, PO-2026-001) are separate UI fields.
 *   - Currency values are always numeric; format via db.formatINR() for display.
 *   - Vendor reliability & effective unit cost computed live from goodsReceipts.
 *   - Maker ≠ Checker enforced in canApprove() and createPO/createSalesOrder.
 *   - Stock incremented ONLY by usableQty = receivedQty - damagedQty on receivePO.
 */
(function () {
  "use strict";

  const STORAGE_KEY = "finlogix_db_v2";
  const SESSION_KEY = "finlogix_session_v2";

  // ═══════════════════════════════════════════════════════════════════════════
  // CURRENCY & ID HELPERS
  // ═══════════════════════════════════════════════════════════════════════════

  function formatINR(val, includeDecimals = true) {
    if (val === null || val === undefined || isNaN(val)) return "₹0.00";
    const num = Number(val);
    const parts = num.toFixed(includeDecimals ? 2 : 0).split(".");
    let intPart = parts[0];
    const decPart = parts.length > 1 ? "." + parts[1] : "";
    const isNeg = intPart.startsWith("-");
    if (isNeg) intPart = intPart.substring(1);
    let lastThree = intPart.substring(intPart.length - 3);
    let otherNumbers = intPart.substring(0, intPart.length - 3);
    if (otherNumbers !== "") {
      lastThree = "," + lastThree;
    }
    const res =
      otherNumbers.replace(/\B(?=(\d{2})+(?!\d))/g, ",") + lastThree;
    return (isNeg ? "-₹" : "₹") + res + (includeDecimals ? decPart : "");
  }

  function parseINR(str) {
    if (typeof str === "number") return str;
    if (!str) return 0;
    const clean = String(str)
      .replace(/[^0-9.-]/g, "")
      .trim();
    const num = parseFloat(clean);
    return isNaN(num) ? 0 : num;
  }

  /** RFC-4122 v4 UUID generator (crypto-safe when available, fallback Math.random) */
  function generateUUID() {
    if (
      typeof crypto !== "undefined" &&
      typeof crypto.randomUUID === "function"
    ) {
      return crypto.randomUUID();
    }
    return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(
      /[xy]/g,
      function (c) {
        const r = (Math.random() * 16) | 0;
        const v = c === "x" ? r : (r & 0x3) | 0x8;
        return v.toString(16);
      },
    );
  }

  /** Sequential human-readable code generator: prefix + zero-padded next number */
  function nextDisplayCode(list, prefix, field, padLen) {
    let max = 0;
    (list || []).forEach(function (item) {
      const val = item[field] || "";
      const m = val.match(/(\d+)$/);
      if (m) {
        const n = parseInt(m[1], 10);
        if (n > max) max = n;
      }
    });
    return prefix + String(max + 1).padStart(padLen || 3, "0");
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // SEED DATA — Victory Sports Emporium v2.0.0
  // Exact copy of frontend/data/seed_data.json embedded as localStorage fallback
  // ═══════════════════════════════════════════════════════════════════════════

  const SEED_DATA = {
    version: "2.0.0",
    schemaArchitecture: "single-warehouse-sports-uuid",
    generated: "2026-11-22",
    shopPolicy: {
      policyId: "30000000-0000-4000-8000-000000000001",
      isSingleton: true,
      shopName: "Victory Sports Emporium",
      shopGstin: "09AABCV4821M1Z5",
      shopAddress:
        "Plot 14, Sports Complex Road, Surajkund, Meerut, UP 250001",
      currency: "INR",
      poApprovalLimit: 50000.0,
      maxDiscountPct: 5.0,
      priceSpikeAlertPct: 10.0,
      minAcceptableMarginPct: 15.0,
      maxVendorDefectPct: 5.0,
      minVendorOntimePct: 80.0,
      updatedBy: "20000000-0000-4000-8000-000000000001",
      updatedAt: "2026-11-20T09:00:00Z",
    },
    roles: [
      {
        roleId: "10000000-0000-4000-8000-000000000001",
        roleCode: "ROLE_SHOP_OWNER",
        displayName: "Shop Owner",
        authorityLevel: 1,
      },
      {
        roleId: "10000000-0000-4000-8000-000000000002",
        roleCode: "ROLE_ACCOUNTANT",
        displayName: "Accountant",
        authorityLevel: 2,
      },
      {
        roleId: "10000000-0000-4000-8000-000000000003",
        roleCode: "ROLE_STOREKEEPER",
        displayName: "Storekeeper",
        authorityLevel: 3,
      },
      {
        roleId: "10000000-0000-4000-8000-000000000004",
        roleCode: "ROLE_PROCUREMENT_CLERK",
        displayName: "Procurement Clerk",
        authorityLevel: 3,
      },
      {
        roleId: "10000000-0000-4000-8000-000000000005",
        roleCode: "ROLE_SALES_OFFICER",
        displayName: "Sales Officer",
        authorityLevel: 3,
      },
    ],
    users: [
      {
        userId: "20000000-0000-4000-8000-000000000001",
        fullName: "Vikram Malhotra",
        email: "vikram@victorysports.in",
        phone: "9811045201",
        roleIds: ["10000000-0000-4000-8000-000000000001"],
        roleCodes: ["ROLE_SHOP_OWNER"],
        roles: ["Shop Owner"],
        authorityLevel: "Level 1 (Shop Owner)",
        level: 1,
        status: "ACTIVE",
        createdBy: null,
        createdAt: "2026-04-01T09:00:00Z",
      },
      {
        userId: "20000000-0000-4000-8000-000000000002",
        fullName: "Sunita Rao",
        email: "sunita@victorysports.in",
        phone: "9811045202",
        roleIds: ["10000000-0000-4000-8000-000000000002"],
        roleCodes: ["ROLE_ACCOUNTANT"],
        roles: ["Accountant"],
        authorityLevel: "Level 2 (Finance)",
        level: 2,
        status: "ACTIVE",
        createdBy: "20000000-0000-4000-8000-000000000001",
        createdAt: "2026-04-02T10:15:00Z",
      },
      {
        userId: "20000000-0000-4000-8000-000000000003",
        fullName: "Arjun Mehta",
        email: "arjun@victorysports.in",
        phone: "9811045203",
        roleIds: ["10000000-0000-4000-8000-000000000003"],
        roleCodes: ["ROLE_STOREKEEPER"],
        roles: ["Storekeeper"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        status: "ACTIVE",
        createdBy: "20000000-0000-4000-8000-000000000001",
        createdAt: "2026-04-03T11:00:00Z",
      },
      {
        userId: "20000000-0000-4000-8000-000000000004",
        fullName: "Rohit Verma",
        email: "rohit@victorysports.in",
        phone: "9811045204",
        roleIds: ["10000000-0000-4000-8000-000000000004"],
        roleCodes: ["ROLE_PROCUREMENT_CLERK"],
        roles: ["Procurement Clerk"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        status: "ACTIVE",
        createdBy: "20000000-0000-4000-8000-000000000001",
        createdAt: "2026-04-05T09:30:00Z",
      },
      {
        userId: "20000000-0000-4000-8000-000000000005",
        fullName: "Priya Sharma",
        email: "priya@victorysports.in",
        phone: "9811045205",
        roleIds: ["10000000-0000-4000-8000-000000000005"],
        roleCodes: ["ROLE_SALES_OFFICER"],
        roles: ["Sales Officer"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        status: "ACTIVE",
        createdBy: "20000000-0000-4000-8000-000000000001",
        createdAt: "2026-04-06T10:00:00Z",
      },
    ],
    products: [
      {
        productId: "40000000-0000-4000-8000-000000000001",
        skuCode: "SPT-BAT-KW01",
        productName: "Grade-A Kashmir Willow Cricket Bat",
        brand: "SG",
        sportCategory: "Cricket",
        sizeSpec: "Short Handle",
        unitOfMeasure: "PCS",
        availableQty: 12,
        safetyBuffer: 15,
        reorderPoint: 30,
        landedCost: 1450.0,
        sellingPrice: 2450.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000002",
        skuCode: "SPT-BALL-LTH",
        productName: "4-Piece Leather Cricket Ball",
        brand: "SG",
        sportCategory: "Cricket",
        sizeSpec: "Standard (156g)",
        unitOfMeasure: "PCS",
        availableQty: 140,
        safetyBuffer: 30,
        reorderPoint: 60,
        landedCost: 260.0,
        sellingPrice: 450.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000003",
        skuCode: "SPT-FB-SZ5",
        productName: "Hand-Stitched Match Football",
        brand: "Nivia",
        sportCategory: "Football",
        sizeSpec: "Size 5",
        unitOfMeasure: "PCS",
        availableQty: 18,
        safetyBuffer: 15,
        reorderPoint: 35,
        landedCost: 480.0,
        sellingPrice: 850.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000004",
        skuCode: "SPT-BAD-RKT",
        productName: "Graphite Badminton Racket",
        brand: "Yonex",
        sportCategory: "Badminton",
        sizeSpec: "4U-G4",
        unitOfMeasure: "PCS",
        availableQty: 45,
        safetyBuffer: 15,
        reorderPoint: 30,
        landedCost: 1150.0,
        sellingPrice: 1950.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000005",
        skuCode: "SPT-BAD-SHT",
        productName: "Feather Shuttlecock Tube",
        brand: "Yonex",
        sportCategory: "Badminton",
        sizeSpec: "12 pcs / Tube",
        unitOfMeasure: "TUBE",
        availableQty: 22,
        safetyBuffer: 20,
        reorderPoint: 40,
        landedCost: 620.0,
        sellingPrice: 1050.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000006",
        skuCode: "SPT-GYM-DB10",
        productName: "Rubber Hex Dumbbell Set",
        brand: "Cosco",
        sportCategory: "Fitness",
        sizeSpec: "10 kg Pair",
        unitOfMeasure: "PAIR",
        availableQty: 36,
        safetyBuffer: 10,
        reorderPoint: 20,
        landedCost: 1680.0,
        sellingPrice: 2800.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000007",
        skuCode: "SPT-CRK-KIT",
        productName: "Youth Cricket Pad & Glove Set",
        brand: "SG",
        sportCategory: "Cricket",
        sizeSpec: "Youth",
        unitOfMeasure: "SET",
        availableQty: 28,
        safetyBuffer: 10,
        reorderPoint: 20,
        landedCost: 1850.0,
        sellingPrice: 3100.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
      {
        productId: "40000000-0000-4000-8000-000000000008",
        skuCode: "SPT-YGA-MAT",
        productName: "6mm Anti-Slip Training Mat",
        brand: "Nivia",
        sportCategory: "Fitness",
        sizeSpec: "6mm (183x61 cm)",
        unitOfMeasure: "PCS",
        availableQty: 65,
        safetyBuffer: 15,
        reorderPoint: 30,
        landedCost: 390.0,
        sellingPrice: 699.0,
        version: 1,
        isActive: true,
        updatedAt: "2026-11-21T16:00:00Z",
      },
    ],
    vendors: [
      {
        vendorId: "50000000-0000-4000-8000-000000000001",
        legalName: "Apex Sporting Goods Co.",
        gstin: "09AABCA7721K1Z8",
        contactPerson: "Rajeev Khanna",
        phone: "9837011223",
        email: "orders@apexsporting.in",
        paymentTerms: "Net 15 Days",
        isActive: true,
        createdAt: "2026-04-10T10:00:00Z",
      },
      {
        vendorId: "50000000-0000-4000-8000-000000000002",
        legalName: "Metro Cheap Sports Traders",
        gstin: "07AABCM9942P1Z2",
        contactPerson: "Deepak Bansal",
        phone: "9810233445",
        email: "sales@metrocheapsports.in",
        paymentTerms: "Net 7 Days",
        isActive: true,
        createdAt: "2026-04-12T10:00:00Z",
      },
      {
        vendorId: "50000000-0000-4000-8000-000000000003",
        legalName: "Nivia Authorized Distributors",
        gstin: "03AABCN5510L1Z9",
        contactPerson: "Harpreet Gill",
        phone: "9814055667",
        email: "dispatch@niviadist.in",
        paymentTerms: "Net 30 Days",
        isActive: true,
        createdAt: "2026-04-15T10:00:00Z",
      },
      {
        vendorId: "50000000-0000-4000-8000-000000000004",
        legalName: "Prime Fitness Exports",
        gstin: "09AABCP3104R1Z4",
        contactPerson: "Nitin Agarwal",
        phone: "9760088991",
        email: "trade@primefitnessexports.in",
        paymentTerms: "Net 15 Days",
        isActive: true,
        createdAt: "2026-10-05T10:00:00Z",
      },
    ],
    vendorProductQuotes: [
      { quoteId: "55000000-0000-4000-8000-000000000001", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000001", quotedUnitPrice: 1450.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000002", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000002", quotedUnitPrice: 260.0, leadTimeDays: 2, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000003", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000003", quotedUnitPrice: 495.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000004", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000004", quotedUnitPrice: 1150.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000005", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000005", quotedUnitPrice: 620.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000006", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000007", quotedUnitPrice: 1850.0, leadTimeDays: 4, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000007", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000001", quotedUnitPrice: 1320.0, leadTimeDays: 5, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000008", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000002", quotedUnitPrice: 235.0, leadTimeDays: 5, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000009", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000003", quotedUnitPrice: 435.0, leadTimeDays: 5, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000010", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000004", quotedUnitPrice: 1040.0, leadTimeDays: 6, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000011", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000005", quotedUnitPrice: 560.0, leadTimeDays: 6, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000012", vendorId: "50000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000007", quotedUnitPrice: 1690.0, leadTimeDays: 6, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000013", vendorId: "50000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000003", quotedUnitPrice: 480.0, leadTimeDays: 2, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000014", vendorId: "50000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000008", quotedUnitPrice: 390.0, leadTimeDays: 2, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000015", vendorId: "50000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000004", quotedUnitPrice: 1190.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000016", vendorId: "50000000-0000-4000-8000-000000000004", productId: "40000000-0000-4000-8000-000000000006", quotedUnitPrice: 1920.0, leadTimeDays: 4, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000017", vendorId: "50000000-0000-4000-8000-000000000004", productId: "40000000-0000-4000-8000-000000000008", quotedUnitPrice: 375.0, leadTimeDays: 4, updatedAt: "2026-11-18T10:00:00Z" },
      { quoteId: "55000000-0000-4000-8000-000000000018", vendorId: "50000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000006", quotedUnitPrice: 1680.0, leadTimeDays: 3, updatedAt: "2026-11-18T10:00:00Z" },
    ],
    purchaseOrders: [
      { poId: "70000000-0000-4000-8000-000000000001", poNumber: "PO-2026-001", vendorId: "50000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 58000.0, expectedDeliveryDate: "2026-09-10", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-09-10T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000001", orderedQty: 40, unitPrice: 1450.0, baselinePrice: 1450.0, lineTotal: 58000.0 }] },
      { poId: "70000000-0000-4000-8000-000000000002", poNumber: "PO-2026-002", vendorId: "50000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 20800.0, expectedDeliveryDate: "2026-09-22", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-09-22T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000002", orderedQty: 80, unitPrice: 260.0, baselinePrice: 260.0, lineTotal: 20800.0 }] },
      { poId: "70000000-0000-4000-8000-000000000003", poNumber: "PO-2026-003", vendorId: "50000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 31000.0, expectedDeliveryDate: "2026-10-08", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-10-08T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000005", orderedQty: 50, unitPrice: 620.0, baselinePrice: 620.0, lineTotal: 31000.0 }] },
      { poId: "70000000-0000-4000-8000-000000000004", poNumber: "PO-2026-004", vendorId: "50000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 55500.0, expectedDeliveryDate: "2026-10-25", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-10-25T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000004", productId: "40000000-0000-4000-8000-000000000007", orderedQty: 30, unitPrice: 1850.0, baselinePrice: 1850.0, lineTotal: 55500.0 }] },
      { poId: "70000000-0000-4000-8000-000000000005", poNumber: "PO-2026-005", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 52800.0, expectedDeliveryDate: "2026-09-14", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-09-14T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000005", productId: "40000000-0000-4000-8000-000000000001", orderedQty: 40, unitPrice: 1320.0, baselinePrice: 1450.0, lineTotal: 52800.0 }] },
      { poId: "70000000-0000-4000-8000-000000000006", poNumber: "PO-2026-006", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 21750.0, expectedDeliveryDate: "2026-09-29", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-09-29T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000006", productId: "40000000-0000-4000-8000-000000000003", orderedQty: 50, unitPrice: 435.0, baselinePrice: 480.0, lineTotal: 21750.0 }] },
      { poId: "70000000-0000-4000-8000-000000000007", poNumber: "PO-2026-007", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 22400.0, expectedDeliveryDate: "2026-10-14", isRiskyVendorOrder: true, cancelReason: null, createdAt: "2026-10-14T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000007", productId: "40000000-0000-4000-8000-000000000005", orderedQty: 40, unitPrice: 560.0, baselinePrice: 620.0, lineTotal: 22400.0 }] },
      { poId: "70000000-0000-4000-8000-000000000008", poNumber: "PO-2026-008", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 31200.0, expectedDeliveryDate: "2026-10-28", isRiskyVendorOrder: true, cancelReason: null, createdAt: "2026-10-28T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000008", productId: "40000000-0000-4000-8000-000000000004", orderedQty: 30, unitPrice: 1040.0, baselinePrice: 1150.0, lineTotal: 31200.0 }] },
      { poId: "70000000-0000-4000-8000-000000000009", poNumber: "PO-2026-009", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 9400.0, expectedDeliveryDate: "2026-11-06", isRiskyVendorOrder: true, cancelReason: null, createdAt: "2026-11-06T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000009", productId: "40000000-0000-4000-8000-000000000002", orderedQty: 40, unitPrice: 235.0, baselinePrice: 260.0, lineTotal: 9400.0 }] },
      { poId: "70000000-0000-4000-8000-000000000010", poNumber: "PO-2026-010", vendorId: "50000000-0000-4000-8000-000000000003", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 28800.0, expectedDeliveryDate: "2026-10-12", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-10-12T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000010", productId: "40000000-0000-4000-8000-000000000003", orderedQty: 60, unitPrice: 480.0, baselinePrice: 480.0, lineTotal: 28800.0 }] },
      { poId: "70000000-0000-4000-8000-000000000011", poNumber: "PO-2026-011", vendorId: "50000000-0000-4000-8000-000000000003", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "RECEIVED", totalAmount: 23400.0, expectedDeliveryDate: "2026-11-02", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-11-02T09:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000011", productId: "40000000-0000-4000-8000-000000000008", orderedQty: 60, unitPrice: 390.0, baselinePrice: 390.0, lineTotal: 23400.0 }] },
      { poId: "70000000-0000-4000-8000-000000000012", poNumber: "PO-2026-012", vendorId: "50000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: "20000000-0000-4000-8000-000000000001", status: "APPROVED", totalAmount: 34500.0, expectedDeliveryDate: "2026-11-24", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-11-20T11:10:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000012", productId: "40000000-0000-4000-8000-000000000004", orderedQty: 30, unitPrice: 1150.0, baselinePrice: 1150.0, lineTotal: 34500.0 }] },
      { poId: "70000000-0000-4000-8000-000000000013", poNumber: "PO-2026-013", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: null, status: "PENDING_APPROVAL", totalAmount: 52800.0, expectedDeliveryDate: "2026-11-27", isRiskyVendorOrder: true, cancelReason: null, createdAt: "2026-11-21T14:20:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000013", productId: "40000000-0000-4000-8000-000000000001", orderedQty: 40, unitPrice: 1320.0, baselinePrice: 1450.0, lineTotal: 52800.0 }] },
      { poId: "70000000-0000-4000-8000-000000000014", poNumber: "PO-2026-014", vendorId: "50000000-0000-4000-8000-000000000004", createdBy: "20000000-0000-4000-8000-000000000003", approvedBy: null, status: "PENDING_APPROVAL", totalAmount: 38400.0, expectedDeliveryDate: "2026-11-26", isRiskyVendorOrder: false, cancelReason: null, createdAt: "2026-11-21T16:45:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000014", productId: "40000000-0000-4000-8000-000000000006", orderedQty: 20, unitPrice: 1920.0, baselinePrice: 1680.0, lineTotal: 38400.0 }] },
      { poId: "70000000-0000-4000-8000-000000000015", poNumber: "PO-2026-015", vendorId: "50000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000004", approvedBy: null, status: "CANCELLED", totalAmount: 17400.0, expectedDeliveryDate: "2026-11-18", isRiskyVendorOrder: true, cancelReason: "Vendor Risk / Quality Concern: Switched order to Nivia Authorized Distributors due to 14% historical defect rate.", createdAt: "2026-11-13T10:00:00Z", items: [{ poItemId: "71000000-0000-4000-8000-000000000015", productId: "40000000-0000-4000-8000-000000000003", orderedQty: 40, unitPrice: 435.0, baselinePrice: 480.0, lineTotal: 17400.0 }] },
    ],
    goodsReceipts: [
      { receiptId: "72000000-0000-4000-8000-000000000001", poId: "70000000-0000-4000-8000-000000000001", poNumber: "PO-2026-001", vendorId: "50000000-0000-4000-8000-000000000001", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-0901", documentUrl: "uploads/grn/GRN-2026-0901.pdf", actualReceivedDate: "2026-09-10", delayDays: 0, remarks: "1 bat handle grip torn in packing", createdAt: "2026-09-10T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000001", poItemId: "71000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000001", receivedQty: 40, damagedQty: 1, usableQty: 39, issueTag: "BROKEN_IN_TRANSIT" }] },
      { receiptId: "72000000-0000-4000-8000-000000000002", poId: "70000000-0000-4000-8000-000000000002", poNumber: "PO-2026-002", vendorId: "50000000-0000-4000-8000-000000000001", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-0902", documentUrl: "uploads/grn/GRN-2026-0902.pdf", actualReceivedDate: "2026-09-21", delayDays: 0, remarks: "All leather balls intact and verified", createdAt: "2026-09-21T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000002", poItemId: "71000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000002", receivedQty: 80, damagedQty: 0, usableQty: 80, issueTag: "NONE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000003", poId: "70000000-0000-4000-8000-000000000003", poNumber: "PO-2026-003", vendorId: "50000000-0000-4000-8000-000000000001", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1003", documentUrl: "uploads/grn/GRN-2026-1003.pdf", actualReceivedDate: "2026-10-08", delayDays: 0, remarks: "1 tube had bent feathers", createdAt: "2026-10-08T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000003", poItemId: "71000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000005", receivedQty: 50, damagedQty: 1, usableQty: 49, issueTag: "DEFECTIVE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000004", poId: "70000000-0000-4000-8000-000000000004", poNumber: "PO-2026-004", vendorId: "50000000-0000-4000-8000-000000000001", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1004", documentUrl: "uploads/grn/GRN-2026-1004.pdf", actualReceivedDate: "2026-10-25", delayDays: 0, remarks: "Clean delivery", createdAt: "2026-10-25T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000004", poItemId: "71000000-0000-4000-8000-000000000004", productId: "40000000-0000-4000-8000-000000000007", receivedQty: 30, damagedQty: 0, usableQty: 30, issueTag: "NONE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000005", poId: "70000000-0000-4000-8000-000000000005", poNumber: "PO-2026-005", vendorId: "50000000-0000-4000-8000-000000000002", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-0905", documentUrl: "uploads/grn/GRN-2026-0905.pdf", actualReceivedDate: "2026-09-18", delayDays: 4, remarks: "Delayed 4 days; 6 bats arrived with cracked toes", createdAt: "2026-09-18T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000005", poItemId: "71000000-0000-4000-8000-000000000005", productId: "40000000-0000-4000-8000-000000000001", receivedQty: 40, damagedQty: 6, usableQty: 34, issueTag: "BROKEN_IN_TRANSIT" }] },
      { receiptId: "72000000-0000-4000-8000-000000000006", poId: "70000000-0000-4000-8000-000000000006", poNumber: "PO-2026-006", vendorId: "50000000-0000-4000-8000-000000000002", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-0906", documentUrl: "uploads/grn/GRN-2026-0906.pdf", actualReceivedDate: "2026-09-29", delayDays: 0, remarks: "7 footballs had leaking air bladders", createdAt: "2026-09-29T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000006", poItemId: "71000000-0000-4000-8000-000000000006", productId: "40000000-0000-4000-8000-000000000003", receivedQty: 50, damagedQty: 7, usableQty: 43, issueTag: "DEFECTIVE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000007", poId: "70000000-0000-4000-8000-000000000007", poNumber: "PO-2026-007", vendorId: "50000000-0000-4000-8000-000000000002", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1007", documentUrl: "uploads/grn/GRN-2026-1007.pdf", actualReceivedDate: "2026-10-19", delayDays: 5, remarks: "Delayed 5 days; 8 shuttle tubes crushed in cartons", createdAt: "2026-10-19T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000007", poItemId: "71000000-0000-4000-8000-000000000007", productId: "40000000-0000-4000-8000-000000000005", receivedQty: 40, damagedQty: 8, usableQty: 32, issueTag: "BROKEN_IN_TRANSIT" }] },
      { receiptId: "72000000-0000-4000-8000-000000000008", poId: "70000000-0000-4000-8000-000000000008", poNumber: "PO-2026-008", vendorId: "50000000-0000-4000-8000-000000000002", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1008", documentUrl: "uploads/grn/GRN-2026-1008.pdf", actualReceivedDate: "2026-10-28", delayDays: 0, remarks: "4 racket frames arrived warped", createdAt: "2026-10-28T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000008", poItemId: "71000000-0000-4000-8000-000000000008", productId: "40000000-0000-4000-8000-000000000004", receivedQty: 30, damagedQty: 4, usableQty: 26, issueTag: "DEFECTIVE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000009", poId: "70000000-0000-4000-8000-000000000009", poNumber: "PO-2026-009", vendorId: "50000000-0000-4000-8000-000000000002", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1109", documentUrl: "uploads/grn/GRN-2026-1109.pdf", actualReceivedDate: "2026-11-06", delayDays: 0, remarks: "3 cricket balls had loose seam stitching", createdAt: "2026-11-06T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000009", poItemId: "71000000-0000-4000-8000-000000000009", productId: "40000000-0000-4000-8000-000000000002", receivedQty: 40, damagedQty: 3, usableQty: 37, issueTag: "DEFECTIVE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000010", poId: "70000000-0000-4000-8000-000000000010", poNumber: "PO-2026-010", vendorId: "50000000-0000-4000-8000-000000000003", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1010", documentUrl: "uploads/grn/GRN-2026-1010.pdf", actualReceivedDate: "2026-10-12", delayDays: 0, remarks: "Factory sealed cartons, zero defects", createdAt: "2026-10-12T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000010", poItemId: "71000000-0000-4000-8000-000000000010", productId: "40000000-0000-4000-8000-000000000003", receivedQty: 60, damagedQty: 0, usableQty: 60, issueTag: "NONE" }] },
      { receiptId: "72000000-0000-4000-8000-000000000011", poId: "70000000-0000-4000-8000-000000000011", poNumber: "PO-2026-011", vendorId: "50000000-0000-4000-8000-000000000003", receivedBy: "20000000-0000-4000-8000-000000000003", receiptRefNumber: "GRN-2026-1111", documentUrl: "uploads/grn/GRN-2026-1111.pdf", actualReceivedDate: "2026-11-02", delayDays: 0, remarks: "On-time delivery, 100% usable", createdAt: "2026-11-02T15:30:00Z", items: [{ receiptItemId: "73000000-0000-4000-8000-000000000011", poItemId: "71000000-0000-4000-8000-000000000011", productId: "40000000-0000-4000-8000-000000000008", receivedQty: 60, damagedQty: 0, usableQty: 60, issueTag: "NONE" }] },
    ],
    customers: [
      { customerId: "60000000-0000-4000-8000-000000000001", customerType: "B2B", companyName: "St. Xavier's School Sports Dept", contactPerson: "Coach R. K. Tiwari", phone: "9837122334", city: "Meerut, UP", gstin: "09AABCS4412D1Z3", creditLimit: 400000.0, status: "ACTIVE", createdAt: "2026-05-01T10:00:00Z" },
      { customerId: "60000000-0000-4000-8000-000000000002", customerType: "B2B", companyName: "Apex Cricket Academy", contactPerson: "Manish Chauhan", phone: "9810455678", city: "Ghaziabad, UP", gstin: "09AABCA8891F1Z7", creditLimit: 300000.0, status: "ACTIVE", createdAt: "2026-05-12T11:30:00Z" },
      { customerId: "60000000-0000-4000-8000-000000000003", customerType: "B2B", companyName: "IronCore Fitness Gym", contactPerson: "Karan Oberoi", phone: "9818766543", city: "Noida, UP", gstin: "09AABCI6623H1Z1", creditLimit: 250000.0, status: "ACTIVE", createdAt: "2026-06-03T14:00:00Z" },
      { customerId: "60000000-0000-4000-8000-000000000004", customerType: "B2B", companyName: "City Youth Football Club", contactPerson: "Sameer Siddiqui", phone: "9760234567", city: "Meerut, UP", gstin: "09AABCC2219J1Z6", creditLimit: 200000.0, status: "ACTIVE", createdAt: "2026-07-18T12:00:00Z" },
      { customerId: "60000000-0000-4000-8000-000000000005", customerType: "WALK_IN", companyName: "Walk-In Cash Customer", contactPerson: "Counter Retail Buyer", phone: null, city: "Local (Shop Counter)", gstin: null, creditLimit: 0.0, status: "ACTIVE", createdAt: "2026-04-01T09:00:00Z" },
    ],
    salesOrders: [
      { orderId: "80000000-0000-4000-8000-000000000001", orderNumber: "SO-2026-101", customerId: "60000000-0000-4000-8000-000000000001", createdBy: "20000000-0000-4000-8000-000000000005", approvedBy: null, materialSubtotal: 61250.0, discountPct: 8.0, discountAmount: 4900.0, deliveryMode: "LOCAL_DELIVERY", deliveryCharge: 450.0, netPayable: 56800.0, status: "PENDING_APPROVAL", createdAt: "2026-11-21T11:30:00Z", items: [{ orderItemId: "81000000-0000-4000-8000-000000000001", productId: "40000000-0000-4000-8000-000000000001", quantity: 25, unitSellingPrice: 2450.0, unitCostSnapshot: 1450.0, lineTotal: 61250.0 }] },
      { orderId: "80000000-0000-4000-8000-000000000002", orderNumber: "SO-2026-102", customerId: "60000000-0000-4000-8000-000000000003", createdBy: "20000000-0000-4000-8000-000000000005", approvedBy: null, materialSubtotal: 55980.0, discountPct: 4.0, discountAmount: 2239.2, deliveryMode: "LOCAL_DELIVERY", deliveryCharge: 600.0, netPayable: 54340.8, status: "AUTO_APPROVED", createdAt: "2026-11-20T15:15:00Z", items: [{ orderItemId: "81000000-0000-4000-8000-000000000002", productId: "40000000-0000-4000-8000-000000000006", quantity: 15, unitSellingPrice: 2800.0, unitCostSnapshot: 1680.0, lineTotal: 42000.0 }, { orderItemId: "81000000-0000-4000-8000-000000000003", productId: "40000000-0000-4000-8000-000000000008", quantity: 20, unitSellingPrice: 699.0, unitCostSnapshot: 390.0, lineTotal: 13980.0 }] },
      { orderId: "80000000-0000-4000-8000-000000000003", orderNumber: "SO-2026-103", customerId: "60000000-0000-4000-8000-000000000002", createdBy: "20000000-0000-4000-8000-000000000005", approvedBy: "20000000-0000-4000-8000-000000000001", materialSubtotal: 33500.0, discountPct: 3.0, discountAmount: 1005.0, deliveryMode: "SHOP_PICKUP", deliveryCharge: 0.0, netPayable: 32495.0, status: "COMPLETED", createdAt: "2026-11-18T13:00:00Z", items: [{ orderItemId: "81000000-0000-4000-8000-000000000004", productId: "40000000-0000-4000-8000-000000000002", quantity: 40, unitSellingPrice: 450.0, unitCostSnapshot: 260.0, lineTotal: 18000.0 }, { orderItemId: "81000000-0000-4000-8000-000000000005", productId: "40000000-0000-4000-8000-000000000007", quantity: 5, unitSellingPrice: 3100.0, unitCostSnapshot: 1850.0, lineTotal: 15500.0 }] },
      { orderId: "80000000-0000-4000-8000-000000000004", orderNumber: "SO-2026-104", customerId: "60000000-0000-4000-8000-000000000005", createdBy: "20000000-0000-4000-8000-000000000005", approvedBy: null, materialSubtotal: 7050.0, discountPct: 0.0, discountAmount: 0.0, deliveryMode: "SHOP_PICKUP", deliveryCharge: 0.0, netPayable: 7050.0, status: "COMPLETED", createdAt: "2026-11-21T17:40:00Z", items: [{ orderItemId: "81000000-0000-4000-8000-000000000006", productId: "40000000-0000-4000-8000-000000000004", quantity: 2, unitSellingPrice: 1950.0, unitCostSnapshot: 1150.0, lineTotal: 3900.0 }, { orderItemId: "81000000-0000-4000-8000-000000000007", productId: "40000000-0000-4000-8000-000000000005", quantity: 3, unitSellingPrice: 1050.0, unitCostSnapshot: 620.0, lineTotal: 3150.0 }] },
    ],
    approvalRequests: [
      { approvalId: "90000000-0000-4000-8000-000000000001", entityType: "PURCHASE_ORDER", entityId: "70000000-0000-4000-8000-000000000013", displayRef: "PO-2026-013", triggerReason: "RISKY_VENDOR", thresholdText: "HIGH_RISK Vendor (14.0% Defect, 60.0% On-Time) & > ₹50,000 Limit", value: 52800.0, requestedBy: "20000000-0000-4000-8000-000000000004", reviewedBy: null, status: "PENDING", remarks: "Cheapest unit quote (₹1,320) selected; effective usable cost is ₹1,534.88 vs Apex ₹1,464.65.", createdAt: "2026-11-21T14:20:00Z", reviewedAt: null },
      { approvalId: "90000000-0000-4000-8000-000000000002", entityType: "PURCHASE_ORDER", entityId: "70000000-0000-4000-8000-000000000014", displayRef: "PO-2026-014", triggerReason: "PRICE_SPIKE", thresholdText: "+14.3% Price Jump (> 10.0% Spike Alert Cap)", value: 38400.0, requestedBy: "20000000-0000-4000-8000-000000000003", reviewedBy: null, status: "PENDING", remarks: "Prime Fitness Exports quoted ₹1,920/pair against ₹1,680 baseline for Rubber Hex Dumbbell Set.", createdAt: "2026-11-21T16:45:00Z", reviewedAt: null },
      { approvalId: "90000000-0000-4000-8000-000000000003", entityType: "SALES_ORDER", entityId: "80000000-0000-4000-8000-000000000001", displayRef: "SO-2026-101", triggerReason: "DISCOUNT_CAP_EXCEEDED", thresholdText: "8.0% Requested Discount (> 5.0% Shop Policy Cap)", value: 56800.0, requestedBy: "20000000-0000-4000-8000-000000000005", reviewedBy: null, status: "PENDING", remarks: "Annual school tournament bulk bat order for St. Xavier's School Sports Dept.", createdAt: "2026-11-21T11:30:00Z", reviewedAt: null },
    ],
    financialAlerts: [
      { alertId: "95000000-0000-4000-8000-000000000001", alertType: "VENDOR_QUALITY_ALERT", productId: "40000000-0000-4000-8000-000000000001", vendorId: "50000000-0000-4000-8000-000000000002", referenceId: "70000000-0000-4000-8000-000000000013", title: "High-Risk Vendor Flagged: Metro Cheap Sports Traders", message: "14.0% damaged goods rate (exceeds 5.0% cap) and 60.0% on-time delivery (below 80.0% target) across 5 receipts. Total breakage loss: ₹20,310.00.", oldValue: 5.0, newValue: 14.0, status: "OPEN", resolvedBy: null, createdAt: "2026-11-21T14:21:00Z" },
      { alertId: "95000000-0000-4000-8000-000000000002", alertType: "PRICE_SPIKE_ALERT", productId: "40000000-0000-4000-8000-000000000006", vendorId: "50000000-0000-4000-8000-000000000004", referenceId: "70000000-0000-4000-8000-000000000014", title: "Supplier Price Spike (+14.3%) on SPT-GYM-DB10", message: "Rubber Hex Dumbbell Set quoted at ₹1,920/pair by Prime Fitness Exports vs ₹1,680 baseline. Consider revising selling price or sourcing from Apex.", oldValue: 1680.0, newValue: 1920.0, status: "OPEN", resolvedBy: null, createdAt: "2026-11-21T16:46:00Z" },
      { alertId: "95000000-0000-4000-8000-000000000003", alertType: "LOW_STOCK_ALERT", productId: "40000000-0000-4000-8000-000000000001", vendorId: null, referenceId: "40000000-0000-4000-8000-000000000001", title: "3 Sports SKUs Below Reorder Point", message: "SPT-BAT-KW01 (12/30), SPT-FB-SZ5 (18/35), and SPT-BAD-SHT (22/40) require replenishment via Stock Shortfalls vendor comparison.", oldValue: 30.0, newValue: 12.0, status: "OPEN", resolvedBy: null, createdAt: "2026-11-21T18:00:00Z" },
    ],
  };

  // ═══════════════════════════════════════════════════════════════════════════
  // PERSISTENCE LAYER
  // ═══════════════════════════════════════════════════════════════════════════

  function loadDB() {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (!stored) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(SEED_DATA));
        return JSON.parse(JSON.stringify(SEED_DATA));
      }
      const parsed = JSON.parse(stored);
      if (parsed.version !== SEED_DATA.version) {
        // Schema version mismatch — purge stale multi-warehouse data
        localStorage.removeItem(STORAGE_KEY);
        localStorage.removeItem("finlogix_db"); // legacy v1 key
        localStorage.setItem(STORAGE_KEY, JSON.stringify(SEED_DATA));
        return JSON.parse(JSON.stringify(SEED_DATA));
      }
      // Backfill missing collections
      var collections = [
        "shopPolicy",
        "roles",
        "users",
        "products",
        "vendors",
        "vendorProductQuotes",
        "purchaseOrders",
        "goodsReceipts",
        "customers",
        "salesOrders",
        "approvalRequests",
        "financialAlerts",
      ];
      collections.forEach(function (k) {
        if (parsed[k] === undefined) {
          parsed[k] = JSON.parse(JSON.stringify(SEED_DATA[k]));
        }
      });
      return parsed;
    } catch (e) {
      console.warn("LocalStorage error, using memory fallback:", e);
      return JSON.parse(JSON.stringify(SEED_DATA));
    }
  }

  function saveDB(data) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    } catch (e) {
      console.error("Failed to save DB to localStorage:", e);
    }
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // VENDOR RELIABILITY SCORECARD (computed live from goodsReceipts — mirrors v_vendor_reliability)
  // ═══════════════════════════════════════════════════════════════════════════

  function computeVendorScorecard(vendorId, data) {
    var policy = data.shopPolicy;
    var receipts = (data.goodsReceipts || []).filter(function (gr) {
      return gr.vendorId === vendorId;
    });

    if (receipts.length === 0) {
      return {
        vendorId: vendorId,
        deliveredOrders: 0,
        onTimeOrders: 0,
        onTimeRatePct: 100.0,
        avgLateDays: 0,
        totalReceivedUnits: 0,
        totalDamagedUnits: 0,
        defectRatePct: 0.0,
        totalDamageLoss: 0,
        reliabilityStatus: "NEW_VENDOR",
      };
    }

    var deliveredOrders = receipts.length;
    var onTimeOrders = 0;
    var totalLateDays = 0;
    var totalReceivedUnits = 0;
    var totalDamagedUnits = 0;
    var totalDamageLoss = 0;

    receipts.forEach(function (gr) {
      if (gr.delayDays <= 0) onTimeOrders++;
      totalLateDays += Math.max(gr.delayDays, 0);

      (gr.items || []).forEach(function (gri) {
        totalReceivedUnits += gri.receivedQty || 0;
        totalDamagedUnits += gri.damagedQty || 0;

        // Find PO item to get unitPrice for damage loss calculation
        if (gri.damagedQty > 0) {
          var po = (data.purchaseOrders || []).find(function (p) {
            return p.poId === gr.poId;
          });
          if (po) {
            var poItem = (po.items || []).find(function (pi) {
              return pi.poItemId === gri.poItemId;
            });
            if (poItem) {
              totalDamageLoss += gri.damagedQty * poItem.unitPrice;
            }
          }
        }
      });
    });

    var onTimeRatePct =
      deliveredOrders > 0
        ? Math.round((onTimeOrders / deliveredOrders) * 10000) / 100
        : 100.0;
    var avgLateDays =
      deliveredOrders > 0
        ? Math.round((totalLateDays / deliveredOrders) * 10) / 10
        : 0;
    var defectRatePct =
      totalReceivedUnits > 0
        ? Math.round((totalDamagedUnits / totalReceivedUnits) * 10000) / 100
        : 0.0;

    var reliabilityStatus = "RELIABLE";
    if (defectRatePct > policy.maxVendorDefectPct ||
        onTimeRatePct < policy.minVendorOntimePct) {
      reliabilityStatus = "HIGH_RISK";
    }

    return {
      vendorId: vendorId,
      deliveredOrders: deliveredOrders,
      onTimeOrders: onTimeOrders,
      onTimeRatePct: onTimeRatePct,
      avgLateDays: avgLateDays,
      totalReceivedUnits: totalReceivedUnits,
      totalDamagedUnits: totalDamagedUnits,
      defectRatePct: defectRatePct,
      totalDamageLoss: totalDamageLoss,
      reliabilityStatus: reliabilityStatus,
    };
  }

  /** effectiveUnitCost = quotedUnitPrice / (1 - defectRatePct / 100) */
  function calcEffectiveUnitCost(quotedUnitPrice, defectRatePct) {
    var divisor = 1 - defectRatePct / 100;
    if (divisor <= 0) return Infinity;
    return Math.round((quotedUnitPrice / divisor) * 100) / 100;
  }

  // ═══════════════════════════════════════════════════════════════════════════
  // PUBLIC API — window.FinLogixDB
  // ═══════════════════════════════════════════════════════════════════════════

  window.FinLogixDB = {
    getAll: loadDB,
    formatINR: formatINR,
    parseINR: parseINR,
    generateUUID: generateUUID,

    // ───────────────────────────────────────────────────────────────────────
    // SHOP POLICY (singleton)
    // ───────────────────────────────────────────────────────────────────────
    getShopPolicy: function () {
      return loadDB().shopPolicy;
    },
    updateShopPolicy: function (updates) {
      var data = loadDB();
      var numericFields = [
        "poApprovalLimit",
        "maxDiscountPct",
        "priceSpikeAlertPct",
        "minAcceptableMarginPct",
        "maxVendorDefectPct",
        "minVendorOntimePct",
      ];
      numericFields.forEach(function (f) {
        if (updates[f] !== undefined) {
          var parsed = parseFloat(updates[f]);
          updates[f] = Number.isFinite(parsed) ? parsed : data.shopPolicy[f];
        }
      });
      Object.assign(data.shopPolicy, updates);
      data.shopPolicy.updatedAt = new Date().toISOString();
      saveDB(data);
      return data.shopPolicy;
    },

    // ───────────────────────────────────────────────────────────────────────
    // PRODUCTS / INVENTORY
    // ───────────────────────────────────────────────────────────────────────
    getProducts: function () {
      return loadDB().products || [];
    },
    getProduct: function (productId) {
      return (loadDB().products || []).find(function (p) {
        return p.productId === productId;
      }) || null;
    },
    getShortfalls: function () {
      return (loadDB().products || []).filter(function (p) {
        return p.isActive && p.availableQty < p.reorderPoint;
      });
    },
    updateProduct: function (productId, updates) {
      var data = loadDB();
      var prod = (data.products || []).find(function (p) {
        return p.productId === productId || p.skuCode === productId;
      });
      if (!prod) return null;
      Object.assign(prod, updates);
      prod.updatedAt = new Date().toISOString();
      saveDB(data);
      return prod;
    },
    resolvePriceSpike: function (skuOrProductId, newSellingPrice) {
      var data = loadDB();
      var prod = (data.products || []).find(function (p) {
        return p.productId === skuOrProductId || p.skuCode === skuOrProductId;
      });
      if (prod) {
        prod.sellingPrice = parseFloat(newSellingPrice);
        prod.updatedAt = new Date().toISOString();
      }
      (data.financialAlerts || []).forEach(function (a) {
        if (
          a.alertType === "PRICE_SPIKE_ALERT" &&
          (a.productId === (prod ? prod.productId : skuOrProductId) ||
            a.title.indexOf(skuOrProductId) !== -1)
        ) {
          a.status = "RESOLVED";
          a.resolvedAt = new Date().toISOString();
        }
      });
      saveDB(data);
      return prod;
    },

    /** Stock shortfall vendor comparison sorted by effectiveUnitCost ASC */
    getVendorComparisonForProduct: function (productId) {
      var data = loadDB();
      var quotes = (data.vendorProductQuotes || []).filter(function (q) {
        return q.productId === productId;
      });
      var results = [];
      quotes.forEach(function (q) {
        var vendor = (data.vendors || []).find(function (v) {
          return v.vendorId === q.vendorId && v.isActive;
        });
        if (!vendor) return;
        var scorecard = computeVendorScorecard(q.vendorId, data);
        var effectiveUnitCost = calcEffectiveUnitCost(
          q.quotedUnitPrice,
          scorecard.defectRatePct,
        );
        var requiresOwnerApproval =
          scorecard.reliabilityStatus === "HIGH_RISK";
        results.push({
          vendorId: q.vendorId,
          legalName: vendor.legalName,
          quotedUnitPrice: q.quotedUnitPrice,
          leadTimeDays: q.leadTimeDays,
          onTimeRatePct: scorecard.onTimeRatePct,
          defectRatePct: scorecard.defectRatePct,
          effectiveUnitCost: effectiveUnitCost,
          reliabilityStatus: scorecard.reliabilityStatus,
          requiresOwnerApproval: requiresOwnerApproval,
        });
      });
      // Sort by effectiveUnitCost ascending, then onTimeRatePct descending
      results.sort(function (a, b) {
        if (a.effectiveUnitCost !== b.effectiveUnitCost)
          return a.effectiveUnitCost - b.effectiveUnitCost;
        return b.onTimeRatePct - a.onTimeRatePct;
      });
      // Mark first as recommended
      if (results.length > 0) results[0].isRecommended = true;
      return results;
    },

    // ───────────────────────────────────────────────────────────────────────
    // VENDORS
    // ───────────────────────────────────────────────────────────────────────
    getVendors: function () {
      return loadDB().vendors || [];
    },
    getVendor: function (vendorId) {
      return (loadDB().vendors || []).find(function (v) {
        return v.vendorId === vendorId;
      }) || null;
    },
    addVendor: function (vendor) {
      var data = loadDB();
      vendor.vendorId = generateUUID();
      vendor.isActive = true;
      vendor.createdAt = new Date().toISOString();
      data.vendors.push(vendor);
      saveDB(data);
      return vendor;
    },

    // ───────────────────────────────────────────────────────────────────────
    // VENDOR PRODUCT QUOTES
    // ───────────────────────────────────────────────────────────────────────
    getVendorQuotes: function (vendorId) {
      return (loadDB().vendorProductQuotes || []).filter(function (q) {
        return q.vendorId === vendorId;
      });
    },
    getAllVendorQuotes: function () {
      return loadDB().vendorProductQuotes || [];
    },
    addVendorQuote: function (quote) {
      var data = loadDB();
      quote.quoteId = generateUUID();
      quote.updatedAt = new Date().toISOString();
      // Upsert: replace existing quote for same vendor + product
      var existIdx = data.vendorProductQuotes.findIndex(function (q) {
        return q.vendorId === quote.vendorId && q.productId === quote.productId;
      });
      if (existIdx >= 0) {
        data.vendorProductQuotes[existIdx] = quote;
      } else {
        data.vendorProductQuotes.push(quote);
      }
      saveDB(data);
      return quote;
    },

    // ───────────────────────────────────────────────────────────────────────
    // VENDOR SCORECARD (computed live from goodsReceipts)
    // ───────────────────────────────────────────────────────────────────────
    getVendorScorecard: function (vendorId) {
      return computeVendorScorecard(vendorId, loadDB());
    },
    calcEffectiveUnitCost: calcEffectiveUnitCost,

    // ───────────────────────────────────────────────────────────────────────
    // PURCHASE ORDERS
    // ───────────────────────────────────────────────────────────────────────
    getOrders: function () {
      return loadDB().purchaseOrders || [];
    },
    getOrder: function (poId) {
      return (loadDB().purchaseOrders || []).find(function (o) {
        return o.poId === poId;
      }) || null;
    },

    /**
     * createPO — Creates a purchase order with guardrail checks:
     *   1. poApprovalLimit → PO_LIMIT_EXCEEDED
     *   2. priceSpikeAlertPct → PRICE_SPIKE
     *   3. vendor HIGH_RISK → RISKY_VENDOR
     * Any guardrail trip routes to PENDING_APPROVAL and creates an approvalRequest.
     */
    createPO: function (poInput) {
      var data = loadDB();
      var policy = data.shopPolicy;
      var user = this.getCurrentUser();

      var poId = generateUUID();
      var poNumber = nextDisplayCode(
        data.purchaseOrders,
        "PO-2026-",
        "poNumber",
        3,
      );

      // Calculate total and build items
      var totalAmount = 0;
      var items = (poInput.items || []).map(function (item) {
        var qty = parseInt(item.orderedQty, 10) || 0;
        var price = parseFloat(item.unitPrice) || 0;
        var baseline = parseFloat(item.baselinePrice) || price;
        var lineTotal = qty * price;
        totalAmount += lineTotal;
        return {
          poItemId: generateUUID(),
          productId: item.productId,
          orderedQty: qty,
          unitPrice: price,
          baselinePrice: baseline,
          lineTotal: lineTotal,
        };
      });

      // Guardrail evaluations
      var triggers = [];
      var vendorScorecard = computeVendorScorecard(poInput.vendorId, data);
      var isRiskyVendor = vendorScorecard.reliabilityStatus === "HIGH_RISK";

      if (isRiskyVendor) {
        triggers.push("RISKY_VENDOR");
      }

      if (totalAmount > policy.poApprovalLimit) {
        triggers.push("PO_LIMIT_EXCEEDED");
      }

      // Price spike check: compare each item's unitPrice against baselinePrice
      items.forEach(function (item) {
        if (item.baselinePrice > 0) {
          var spikePct =
            ((item.unitPrice - item.baselinePrice) / item.baselinePrice) * 100;
          if (spikePct > policy.priceSpikeAlertPct) {
            if (triggers.indexOf("PRICE_SPIKE") === -1) {
              triggers.push("PRICE_SPIKE");
            }
          }
        }
      });

      var needsApproval = triggers.length > 0;
      var status = needsApproval ? "PENDING_APPROVAL" : "APPROVED";

      var expectedDate =
        poInput.expectedDeliveryDate ||
        new Date(Date.now() + 7 * 24 * 60 * 60 * 1000)
          .toISOString()
          .split("T")[0];

      var newPO = {
        poId: poId,
        poNumber: poNumber,
        vendorId: poInput.vendorId,
        createdBy: user ? user.userId : poInput.createdBy,
        approvedBy: null,
        status: status,
        totalAmount: totalAmount,
        expectedDeliveryDate: expectedDate,
        isRiskyVendorOrder: isRiskyVendor,
        cancelReason: null,
        createdAt: new Date().toISOString(),
        items: items,
      };

      data.purchaseOrders.unshift(newPO);

      // Create a SINGLE approval request using precedence (RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED) with combined thresholdText
      if (needsApproval) {
        var primaryTrigger = "PO_LIMIT_EXCEEDED";
        if (triggers.indexOf("RISKY_VENDOR") !== -1) {
          primaryTrigger = "RISKY_VENDOR";
        } else if (triggers.indexOf("PRICE_SPIKE") !== -1) {
          primaryTrigger = "PRICE_SPIKE";
        }

        var vendor = (data.vendors || []).find(function (v) {
          return v.vendorId === poInput.vendorId;
        });

        var thresholdParts = [];
        if (triggers.indexOf("RISKY_VENDOR") !== -1) {
          thresholdParts.push(
            "HIGH_RISK Vendor (" +
            vendorScorecard.defectRatePct.toFixed(1) +
            "% Defect, " +
            vendorScorecard.onTimeRatePct.toFixed(1) +
            "% On-Time)"
          );
        }
        if (triggers.indexOf("PRICE_SPIKE") !== -1) {
          thresholdParts.push(
            "> " +
            policy.priceSpikeAlertPct.toFixed(1) +
            "% Spike Alert Cap"
          );
        }
        if (triggers.indexOf("PO_LIMIT_EXCEEDED") !== -1) {
          thresholdParts.push(
            "> " + formatINR(policy.poApprovalLimit, false) + " Limit"
          );
        }

        data.approvalRequests.unshift({
          approvalId: generateUUID(),
          entityType: "PURCHASE_ORDER",
          entityId: poId,
          displayRef: poNumber,
          triggerReason: primaryTrigger,
          thresholdText: thresholdParts.join(" & "),
          value: totalAmount,
          requestedBy: user ? user.userId : poInput.createdBy,
          reviewedBy: null,
          status: "PENDING",
          remarks:
            poInput.remarks ||
            (vendor ? "PO to " + (vendor.legalName || vendor.vendorName) : "Purchase Order commitment"),
          createdAt: new Date().toISOString(),
          reviewedAt: null,
        });

        // Also create financial alerts for price spikes
        if (triggers.indexOf("PRICE_SPIKE") !== -1) {
          items.forEach(function (item) {
            if (item.baselinePrice > 0) {
              var spikePct =
                ((item.unitPrice - item.baselinePrice) / item.baselinePrice) *
                100;
              if (spikePct > policy.priceSpikeAlertPct) {
                var product = (data.products || []).find(function (p) {
                  return p.productId === item.productId;
                });
                var vendor = (data.vendors || []).find(function (v) {
                  return v.vendorId === poInput.vendorId;
                });
                data.financialAlerts.unshift({
                  alertId: generateUUID(),
                  alertType: "PRICE_SPIKE_ALERT",
                  productId: item.productId,
                  vendorId: poInput.vendorId,
                  referenceId: poId,
                  title:
                    "Supplier Price Spike (+" +
                    spikePct.toFixed(1) +
                    "%) on " +
                    (product ? product.skuCode : ""),
                  message:
                    (product ? product.productName : "") +
                    " quoted at " +
                    formatINR(item.unitPrice) +
                    " by " +
                    (vendor ? vendor.legalName : "") +
                    " vs " +
                    formatINR(item.baselinePrice) +
                    " baseline.",
                  oldValue: item.baselinePrice,
                  newValue: item.unitPrice,
                  status: "OPEN",
                  resolvedBy: null,
                  createdAt: new Date().toISOString(),
                });
              }
            }
          });
        }
      }

      saveDB(data);
      return newPO;
    },

    cancelPO: function (poId, cancelReason) {
      var data = loadDB();
      var po = (data.purchaseOrders || []).find(function (o) {
        return o.poId === poId;
      });
      if (!po) return null;
      if (po.status !== "APPROVED" && po.status !== "PENDING_APPROVAL")
        return null;

      po.status = "CANCELLED";
      po.cancelReason = cancelReason || "Cancelled by user";

      // Also update any pending approval requests
      (data.approvalRequests || []).forEach(function (a) {
        if (a.entityId === poId && a.status === "PENDING") {
          a.status = "REJECTED";
          a.remarks = "PO Cancelled: " + po.cancelReason;
          a.reviewedAt = new Date().toISOString();
        }
      });

      saveDB(data);
      return po;
    },

    /**
     * receivePO — Goods Receipt with damage tracking
     * payload: { receiptRefNumber, documentUrl, actualReceivedDate, remarks,
     *            items: [{ poItemId, receivedQty, damagedQty, issueTag }] }
     * - Computes delayDays = actualReceivedDate - expectedDeliveryDate
     * - Adds ONLY usableQty (receivedQty - damagedQty) to products.availableQty
     * - Raises VENDOR_QUALITY_ALERT if any damagedQty > 0
     */
    receivePO: function (poId, payload) {
      var data = loadDB();
      var po = (data.purchaseOrders || []).find(function (o) {
        return o.poId === poId;
      });
      if (!po || po.status !== "APPROVED") return null;

      var user = this.getCurrentUser();
      var expectedDate = new Date(po.expectedDeliveryDate + "T00:00:00Z");
      var actualDate = new Date(
        payload.actualReceivedDate + "T00:00:00Z",
      );
      var delayDays = Math.max(
        0,
        Math.round(
          (actualDate.getTime() - expectedDate.getTime()) /
            (1000 * 60 * 60 * 24),
        ),
      );

      var receiptId = generateUUID();
      var receiptItems = [];
      var hasDamage = false;
      var totalDamagedInReceipt = 0;

      (payload.items || []).forEach(function (item) {
        var receivedQty = parseInt(item.receivedQty, 10);
        var damagedQty = parseInt(item.damagedQty, 10) || 0;
        if (isNaN(receivedQty) || receivedQty < 0) {
          throw new Error("Received quantity cannot be negative.");
        }
        if (damagedQty < 0) {
          throw new Error("Damaged quantity cannot be negative.");
        }
        if (damagedQty > receivedQty) {
          throw new Error(
            "Damaged quantity (" +
              damagedQty +
              ") cannot exceed received quantity (" +
              receivedQty +
              ").",
          );
        }
        var usableQty = receivedQty - damagedQty;

        // Find the PO item to get productId
        var poItem = null;
        (po.items || []).forEach(function (pi) {
          if (pi.poItemId === item.poItemId) poItem = pi;
        });
        var productId = poItem ? poItem.productId : item.productId;

        receiptItems.push({
          receiptItemId: generateUUID(),
          poItemId: item.poItemId,
          productId: productId,
          receivedQty: receivedQty,
          damagedQty: damagedQty,
          usableQty: usableQty,
          issueTag: item.issueTag || (damagedQty > 0 ? "DEFECTIVE" : "NONE"),
        });

        // Add ONLY usable qty to product stock
        if (productId) {
          var product = (data.products || []).find(function (p) {
            return p.productId === productId;
          });
          if (product) {
            product.availableQty =
              (product.availableQty || 0) + usableQty;
            product.status =
              product.availableQty >= product.reorderPoint
                ? "Healthy Stock"
                : "Low Stock";
            product.updatedAt = new Date().toISOString();
            product.version = (product.version || 0) + 1;
          }
        }

        if (damagedQty > 0) {
          hasDamage = true;
          totalDamagedInReceipt += damagedQty;
        }
      });

      var receipt = {
        receiptId: receiptId,
        poId: poId,
        poNumber: po.poNumber,
        vendorId: po.vendorId,
        receivedBy: user ? user.userId : payload.receivedBy,
        receiptRefNumber: payload.receiptRefNumber,
        documentUrl: payload.documentUrl || "",
        actualReceivedDate: payload.actualReceivedDate,
        delayDays: delayDays,
        remarks: payload.remarks || "",
        createdAt: new Date().toISOString(),
        items: receiptItems,
      };

      data.goodsReceipts.push(receipt);
      po.status = "RECEIVED";

      // Raise VENDOR_QUALITY_ALERT if any damage OR if scorecard drops to HIGH_RISK
      var scorecard = computeVendorScorecard(po.vendorId, data);
      var isHighRisk = scorecard.reliabilityStatus === "HIGH_RISK";
      if (hasDamage || (delayDays > 0 && isHighRisk)) {
        var vendor = (data.vendors || []).find(function (v) {
          return v.vendorId === po.vendorId;
        });
        var vendorLegalName = vendor
          ? vendor.legalName || vendor.vendorName
          : "Unknown Vendor";
        var alertTitle = hasDamage
          ? "Damaged Goods Received: " + vendorLegalName
          : "Vendor Reliability Downgraded to HIGH_RISK: " + vendorLegalName;
        var alertMsg = hasDamage
          ? totalDamagedInReceipt +
            " damaged unit(s) received on " +
            po.poNumber +
            ". Vendor defect rate is now " +
            scorecard.defectRatePct.toFixed(1) +
            "%. Reliability: " +
            scorecard.reliabilityStatus
          : "Delivery on " +
            po.poNumber +
            " was delayed by " +
            delayDays +
            " day(s). Vendor on-time rate dropped to " +
            scorecard.onTimeRatePct.toFixed(1) +
            "%, triggering HIGH_RISK status.";

        data.financialAlerts.unshift({
          alertId: generateUUID(),
          alertType: "VENDOR_QUALITY_ALERT",
          productId: receiptItems[0] ? receiptItems[0].productId : null,
          vendorId: po.vendorId,
          referenceId: poId,
          title: alertTitle,
          message: alertMsg,
          oldValue: 0,
          newValue: hasDamage ? totalDamagedInReceipt : delayDays,
          status: "OPEN",
          resolvedBy: null,
          createdAt: new Date().toISOString(),
        });
      }

      saveDB(data);
      return { po: po, receipt: receipt };
    },

    // ───────────────────────────────────────────────────────────────────────
    // GOODS RECEIPTS (read-only)
    // ───────────────────────────────────────────────────────────────────────
    getGoodsReceipts: function () {
      return loadDB().goodsReceipts || [];
    },
    getGoodsReceiptByPO: function (poId) {
      return (loadDB().goodsReceipts || []).find(function (gr) {
        return gr.poId === poId;
      }) || null;
    },

    // ───────────────────────────────────────────────────────────────────────
    // CUSTOMERS
    // ───────────────────────────────────────────────────────────────────────
    getCustomers: function () {
      return loadDB().customers || [];
    },
    getCustomer: function (customerId) {
      return (loadDB().customers || []).find(function (c) {
        return c.customerId === customerId;
      }) || null;
    },
    addCustomer: function (cust) {
      var data = loadDB();
      cust.customerId = generateUUID();
      cust.status = cust.status || "ACTIVE";
      cust.creditLimit = parseFloat(cust.creditLimit) || 0;
      cust.createdAt = new Date().toISOString();
      if (cust.customerType === "WALK_IN") {
        cust.gstin = null;
        cust.creditLimit = 0;
      }
      data.customers.unshift(cust);
      saveDB(data);
      return cust;
    },

    /** Calculate B2B customer's existing open exposure (unpaid outstanding) */
    getCustomerExposure: function (customerId) {
      var orders = loadDB().salesOrders || [];
      var exposure = 0;
      orders.forEach(function (o) {
        if (
          o.customerId === customerId &&
          o.status !== "COMPLETED" &&
          o.status !== "CANCELLED" &&
          o.status !== "REJECTED"
        ) {
          exposure += o.netPayable || 0;
        }
      });
      return exposure;
    },

    // ───────────────────────────────────────────────────────────────────────
    // SALES ORDERS
    // ───────────────────────────────────────────────────────────────────────
    getSalesOrders: function () {
      return loadDB().salesOrders || [];
    },
    getQuotations: function () {
      return this.getSalesOrders();
    },
    getSalesOrder: function (orderId) {
      return (loadDB().salesOrders || []).find(function (o) {
        return o.orderId === orderId;
      }) || null;
    },

    /**
     * createSalesOrder — Creates sales order with:
     *   - B2B credit check: existing_exposure + netPayable > creditLimit → blocked
     *   - WALK_IN: no credit check, default SHOP_PICKUP, ₹0 delivery
     *   - Discount > shopPolicy.maxDiscountPct → PENDING_APPROVAL (DISCOUNT_CAP_EXCEEDED)
     *   - Otherwise → AUTO_APPROVED
     */
    createSalesOrder: function (soInput) {
      var data = loadDB();
      var policy = data.shopPolicy;
      var user = this.getCurrentUser();

      var orderId = generateUUID();
      var orderNumber = nextDisplayCode(
        data.salesOrders,
        "SO-2026-",
        "orderNumber",
        3,
      );

      var customer = (data.customers || []).find(function (c) {
        return c.customerId === soInput.customerId;
      });

      // Build items and calculate subtotal
      var materialSubtotal = 0;
      var items = (soInput.items || []).map(function (item) {
        var qty = parseInt(item.quantity, 10) || 0;
        var sellingPrice = parseFloat(item.unitSellingPrice) || 0;
        var lineTotal = qty * sellingPrice;
        materialSubtotal += lineTotal;

        var product = (data.products || []).find(function (p) {
          return p.productId === item.productId;
        });

        return {
          orderItemId: generateUUID(),
          productId: item.productId,
          quantity: qty,
          unitSellingPrice: sellingPrice,
          unitCostSnapshot: product ? product.landedCost : 0,
          lineTotal: lineTotal,
        };
      });

      var discountPct = parseFloat(soInput.discountPct) || 0;
      var discountAmount = (materialSubtotal * discountPct) / 100;

      // Delivery mode handling
      var deliveryMode = soInput.deliveryMode || "SHOP_PICKUP";
      var deliveryCharge = parseFloat(soInput.deliveryCharge) || 0;
      if (customer && customer.customerType === "WALK_IN") {
        deliveryMode = "SHOP_PICKUP";
        deliveryCharge = 0;
      }
      if (deliveryMode === "SHOP_PICKUP") {
        deliveryCharge = 0;
      }

      var netPayable = materialSubtotal - discountAmount + deliveryCharge;

      // B2B Credit Check
      if (customer && customer.customerType === "B2B") {
        var existingExposure = this.getCustomerExposure(
          soInput.customerId,
        );
        if (existingExposure + netPayable > customer.creditLimit) {
          throw new Error(
            "B2B Credit Limit Exceeded: Existing exposure " +
              formatINR(existingExposure) +
              " + " +
              formatINR(netPayable) +
              " = " +
              formatINR(existingExposure + netPayable) +
              " exceeds credit limit of " +
              formatINR(customer.creditLimit),
          );
        }
      }

      // Discount policy check
      var needsApproval = discountPct > policy.maxDiscountPct;
      var status = needsApproval ? "PENDING_APPROVAL" : "AUTO_APPROVED";

      var newOrder = {
        orderId: orderId,
        orderNumber: orderNumber,
        customerId: soInput.customerId,
        createdBy: user ? user.userId : soInput.createdBy,
        approvedBy: null,
        materialSubtotal: materialSubtotal,
        discountPct: discountPct,
        discountAmount: discountAmount,
        deliveryMode: deliveryMode,
        deliveryCharge: deliveryCharge,
        netPayable: netPayable,
        status: status,
        createdAt: new Date().toISOString(),
        items: items,
      };

      data.salesOrders.unshift(newOrder);

      if (needsApproval) {
        data.approvalRequests.unshift({
          approvalId: generateUUID(),
          entityType: "SALES_ORDER",
          entityId: orderId,
          displayRef: orderNumber,
          triggerReason: "DISCOUNT_CAP_EXCEEDED",
          thresholdText:
            discountPct.toFixed(1) +
            "% Requested Discount (> " +
            policy.maxDiscountPct.toFixed(1) +
            "% Shop Policy Cap)",
          value: netPayable,
          requestedBy: user ? user.userId : soInput.createdBy,
          reviewedBy: null,
          status: "PENDING",
          remarks: soInput.remarks || "",
          createdAt: new Date().toISOString(),
          reviewedAt: null,
        });
      }

      saveDB(data);
      return newOrder;
    },

    /**
     * completeSalesOrder — Deducts stock atomically and marks order COMPLETED.
     * Only works on AUTO_APPROVED or APPROVED orders.
     */
    completeSalesOrder: function (orderId) {
      var data = loadDB();
      var order = (data.salesOrders || []).find(function (o) {
        return o.orderId === orderId;
      });
      if (!order) return null;
      if (
        order.status !== "AUTO_APPROVED" &&
        order.status !== "APPROVED"
      )
        return null;

      // Deduct stock
      (order.items || []).forEach(function (item) {
        var product = (data.products || []).find(function (p) {
          return p.productId === item.productId;
        });
        if (product) {
          if (product.availableQty < item.quantity) {
            throw new Error(
              "Insufficient stock for " +
                product.skuCode +
                ": available " +
                product.availableQty +
                ", required " +
                item.quantity,
            );
          }
          product.availableQty -= item.quantity;
          if (product.availableQty < product.reorderPoint) {
            product.status = "Low Stock";
          }
          product.updatedAt = new Date().toISOString();
          product.version = (product.version || 0) + 1;

          // Raise low stock alert if below reorder point
          if (product.availableQty < product.reorderPoint) {
            var existingAlert = (data.financialAlerts || []).find(
              function (a) {
                return (
                  a.alertType === "LOW_STOCK_ALERT" &&
                  a.productId === product.productId &&
                  a.status === "OPEN"
                );
              },
            );
            if (!existingAlert) {
              data.financialAlerts.unshift({
                alertId: generateUUID(),
                alertType: "LOW_STOCK_ALERT",
                productId: product.productId,
                vendorId: null,
                referenceId: product.productId,
                title: "Low Stock: " + product.skuCode,
                message:
                  product.productName +
                  " (" +
                  product.availableQty +
                  "/" +
                  product.reorderPoint +
                  ") requires replenishment.",
                oldValue: product.reorderPoint,
                newValue: product.availableQty,
                status: "OPEN",
                resolvedBy: null,
                createdAt: new Date().toISOString(),
              });
            }
          }
        }
      });

      order.status = "COMPLETED";
      saveDB(data);
      return order;
    },

    // ───────────────────────────────────────────────────────────────────────
    // APPROVALS (Maker ≠ Checker)
    // ───────────────────────────────────────────────────────────────────────
    getApprovals: function () {
      return loadDB().approvalRequests || [];
    },

    /**
     * canApprove — Maker ≠ Checker enforcement
     * Returns { allowed: boolean, reason: string }
     */
    canApprove: function (approval, currentUser) {
      if (!approval || !currentUser)
        return { allowed: false, reason: "Missing user context" };

      var currentUserId = currentUser.userId || currentUser.id;
      var isCreator = approval.requestedBy === currentUserId;
      if (isCreator) {
        return {
          allowed: false,
          isSelfApproval: true,
          reason:
            "Maker-Checker Rule (created_by ≠ approved_by): " +
            (currentUser.fullName || currentUser.name) +
            " cannot approve their own request.",
        };
      }

      // Only L1 (Shop Owner) or L2 (Accountant) can approve
      if (currentUser.level === 1) {
        return {
          allowed: true,
          reason: "Shop Owner (Level 1) Executive Sign-Off",
        };
      }
      if (currentUser.level === 2) {
        return { allowed: true, reason: "Accountant (Level 2) Sign-Off" };
      }
      return {
        allowed: false,
        reason:
          "Insufficient authority: " +
          (currentUser.fullName || currentUser.name) +
          " is Level " +
          currentUser.level +
          " (Requires Level 1 or 2)",
      };
    },

    updateApprovalStatus: function (approvalId, decision, reviewerUser, remarks) {
      var data = loadDB();
      var approval = (data.approvalRequests || []).find(function (a) {
        return (
          a.approvalId === approvalId ||
          a.displayRef === approvalId ||
          a.entityId === approvalId
        );
      });
      if (!approval) return null;

      var normDecision = String(decision).toUpperCase() === "APPROVED" ? "APPROVED" : "REJECTED";

      if (reviewerUser) {
        var check = this.canApprove(approval, reviewerUser);
        if (!check.allowed) {
          throw new Error(check.reason);
        }
      }

      approval.status = normDecision; // 'APPROVED' or 'REJECTED'
      approval.reviewedBy = reviewerUser
        ? (reviewerUser.userId || reviewerUser.id)
        : null;
      approval.reviewedAt = new Date().toISOString();
      if (remarks) approval.remarks = remarks;

      // Cascade status to the linked entity
      if (approval.entityType === "PURCHASE_ORDER") {
        var po = (data.purchaseOrders || []).find(function (p) {
          return p.poId === approval.entityId || p.poNumber === approval.displayRef;
        });
        if (po) {
          po.status = normDecision === "APPROVED" ? "APPROVED" : "REJECTED";
          if (normDecision === "APPROVED" && reviewerUser) {
            po.approvedBy = reviewerUser.userId || reviewerUser.id;
          }
        }
      } else if (approval.entityType === "SALES_ORDER") {
        var so = (data.salesOrders || []).find(function (o) {
          return o.orderId === approval.entityId || o.orderNumber === approval.displayRef;
        });
        if (so) {
          so.status = normDecision === "APPROVED" ? "APPROVED" : "REJECTED";
          if (normDecision === "APPROVED" && reviewerUser) {
            so.approvedBy = reviewerUser.userId || reviewerUser.id;
          }
        }
      }

      saveDB(data);
      return approval;
    },

    // ───────────────────────────────────────────────────────────────────────
    // FINANCIAL ALERTS
    // ───────────────────────────────────────────────────────────────────────
    getAlerts: function () {
      return loadDB().financialAlerts || [];
    },
    getActiveAlerts: function () {
      return (loadDB().financialAlerts || []).filter(function (a) {
        return a.status === "OPEN";
      });
    },
    resolveAlert: function (alertId, resolvedByUserId) {
      var data = loadDB();
      var alert = (data.financialAlerts || []).find(function (a) {
        return a.alertId === alertId;
      });
      if (!alert) return null;
      alert.status = "RESOLVED";
      alert.resolvedBy = resolvedByUserId || null;
      saveDB(data);
      return alert;
    },

    // ───────────────────────────────────────────────────────────────────────
    // USERS (single-shop staff, 5 roles)
    // ───────────────────────────────────────────────────────────────────────
    getUsers: function () {
      return loadDB().users || [];
    },
    getUser: function (idOrEmail) {
      if (!idOrEmail) return null;
      var users = loadDB().users || [];
      return (
        users.find(function (u) {
          return (
            u.userId === idOrEmail ||
            u.id === idOrEmail ||
            u.email === idOrEmail ||
            u.fullName === idOrEmail ||
            u.name === idOrEmail
          );
        }) || null
      );
    },
    getRoles: function () {
      return loadDB().roles || [];
    },
    addUser: function (user) {
      var data = loadDB();
      user.userId = generateUUID();
      user.status = user.status || "ACTIVE";
      user.createdAt = new Date().toISOString();
      var currentUser = this.getCurrentUser();
      user.createdBy = currentUser ? currentUser.userId : null;
      data.users.unshift(user);
      saveDB(data);
      return user;
    },
    updateUser: function (userId, updates) {
      var data = loadDB();
      var idx = data.users.findIndex(function (u) {
        return u.userId === userId || u.email === userId;
      });
      if (idx === -1) return null;
      Object.assign(data.users[idx], updates);
      // Keep session synced
      var sess = this.getCurrentUser();
      if (sess && sess.userId === data.users[idx].userId) {
        this.setCurrentUser(data.users[idx]);
      }
      saveDB(data);
      return data.users[idx];
    },
    deleteUser: function (userId) {
      var data = loadDB();
      var idx = data.users.findIndex(function (u) {
        return (
          u.userId === userId ||
          u.id === userId ||
          u.email === userId ||
          u.fullName === userId
        );
      });
      if (idx === -1) return false;
      data.users.splice(idx, 1);
      saveDB(data);
      return true;
    },

    // ───────────────────────────────────────────────────────────────────────
    // SESSION MANAGEMENT
    // ───────────────────────────────────────────────────────────────────────
    getCurrentUser: function () {
      try {
        var sess = localStorage.getItem(SESSION_KEY);
        if (sess) return JSON.parse(sess);
      } catch (e) {
        console.warn("Session retrieval error:", e);
      }
      return SEED_DATA.users[0]; // Default: Shop Owner
    },
    setCurrentUser: function (user) {
      try {
        localStorage.setItem(SESSION_KEY, JSON.stringify(user));
      } catch (e) {
        console.error("Failed to set session:", e);
      }
    },
    clearSession: function () {
      try {
        localStorage.removeItem(SESSION_KEY);
      } catch (e) {
        console.error("Failed to clear session:", e);
      }
    },

    // ───────────────────────────────────────────────────────────────────────
    // RESET DATABASE
    // ───────────────────────────────────────────────────────────────────────
    reset: function () {
      try {
        localStorage.removeItem(STORAGE_KEY);
        localStorage.removeItem(SESSION_KEY);
        localStorage.removeItem("finlogix_db"); // legacy v1 key
        localStorage.removeItem("finlogix_session"); // legacy v1 session
        localStorage.removeItem("finlogix_active_customer");
        localStorage.removeItem("finlogix_cart");
        localStorage.setItem(STORAGE_KEY, JSON.stringify(SEED_DATA));
        if (window.showToast) {
          window.showToast(
            "Demo database restored to Victory Sports Emporium seed state.",
            "info",
          );
        }
        setTimeout(function () {
          window.location.reload();
        }, 450);
      } catch (e) {
        console.error("Failed to reset DB:", e);
      }
    },
  };

  // Auto-load on DOMContentLoaded
  document.addEventListener("DOMContentLoaded", function () {
    loadDB();
    var resetBtn = document.getElementById("btn-reset-db");
    if (resetBtn) {
      resetBtn.addEventListener("click", function (e) {
        e.preventDefault();
        window.FinLogixDB.reset();
      });
    }
  });
})();
