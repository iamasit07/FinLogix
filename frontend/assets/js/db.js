/**
 * FinLogix — LocalStorage Mock Database Engine (Fixed & Faculty-Audit Ready)
 * Full CRUD persistence across all 19 pages with collision-safe IDs.
 */
(function () {
  "use strict";

  const STORAGE_KEY = "finlogix_db";
  const SESSION_KEY = "finlogix_session";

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
    const res = otherNumbers.replace(/\B(?=(\d{2})+(?!\d))/g, ",") + lastThree;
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

  // Collision-safe sequential ID generator
  function nextSeqId(list, prefix, fallbackStart) {
    let max = fallbackStart;
    (list || []).forEach((item) => {
      const m = String(item.id || "").match(/(\d+)$/);
      if (m) {
        const n = parseInt(m[1], 10);
        if (n > max) max = n;
      }
    });
    return prefix + (max + 1);
  }

  const INITIAL_SEED_DATA = {
    version: "1.1.0",
    tenant: {
      id: "T-001",
      name: "Ramesh Logistics Pvt Ltd",
      owner: "Ramesh Gupta",
      currency: "INR",
    },
    tenants: [
      {
        id: "T-001",
        business: "Ramesh Logistics Pvt Ltd",
        owner: "Ramesh Gupta",
        usersCount: 12,
        facilitiesCount: 3,
        status: "Optimal",
        compliance: "Compliant",
      },
      {
        id: "T-002",
        business: "Gupta Freight Services",
        owner: "Sunita Gupta",
        usersCount: 8,
        facilitiesCount: 2,
        status: "Optimal",
        compliance: "Compliant",
      },
      {
        id: "T-003",
        business: "Verma Supply Chain Co",
        owner: "Ajay Verma",
        usersCount: 5,
        facilitiesCount: 1,
        status: "Latency Alert",
        compliance: "Policy Violation",
      },
    ],
    users: [
      {
        id: "usr-1",
        name: "Ramesh Gupta",
        email: "ramesh@rameshlogistics.in",
        phone: "98111 00001",
        department: "Executive Management",
        roles: ["Business Owner"],
        authorityLevel: "Level 1 (Full Owner)",
        level: 1,
        facilities: ["All Facilities"],
        status: "Active",
      },
      {
        id: "usr-2",
        name: "Arjun Mehta",
        email: "arjun@rameshlogistics.in",
        phone: "98112 44321",
        department: "Operations Management",
        roles: ["Senior Manager", "Inventory Manager"],
        authorityLevel: "Level 2 (Managerial)",
        level: 2,
        facilities: ["WH-NOI-03", "WH-GGN-01"],
        status: "Active",
      },
      {
        id: "usr-3",
        name: "Sunita Rao",
        email: "sunita@rameshlogistics.in",
        phone: "98223 55432",
        department: "Finance & Accounts",
        roles: ["Accountant"],
        authorityLevel: "Level 2 (Managerial)",
        level: 2,
        facilities: ["All Facilities"],
        status: "Active",
      },
      {
        id: "usr-4",
        name: "Vikram Singh",
        email: "vikram@rameshlogistics.in",
        phone: "98334 66543",
        department: "Warehousing & Inventory",
        roles: ["Inventory Manager"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        facilities: ["WH-NOI-03"],
        status: "Active",
      },
      {
        id: "usr-5",
        name: "Amit Verma",
        email: "amit@rameshlogistics.in",
        phone: "98445 77654",
        department: "Vendor Procurement",
        roles: ["Procurement Officer"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        facilities: ["All Facilities"],
        status: "Active",
      },
      {
        id: "usr-6",
        name: "Deepak Yadav",
        email: "deepak@rameshlogistics.in",
        phone: "98556 88765",
        department: "Dispatch & Transport",
        roles: ["Logistics Manager"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        facilities: ["All Facilities"],
        status: "Active",
      },
      {
        id: "usr-7",
        name: "Priya Sharma",
        email: "priya@rameshlogistics.in",
        phone: "98667 99876",
        department: "Commercial Sales",
        roles: ["Sales Officer"],
        authorityLevel: "Level 3 (Operations)",
        level: 3,
        facilities: ["WH-MRT-02"],
        status: "Active",
      },
    ],
    facilities: [
      {
        code: "WH-GGN-01",
        name: "Gurugram Regional Hub",
        address:
          "Plot 12, Sector 18, Industrial Area, Gurugram, Haryana - 122015",
        supervisor: "Rajiv Nair (98111 22334)",
        storageSqFt: 12500,
        utilisedPct: 72.0,
        isDefault: true,
      },
      {
        code: "WH-NOI-03",
        name: "Noida Facility",
        address:
          "B-42, Sector 63, Logistics Zone, Noida, Uttar Pradesh - 201301",
        supervisor: "Vikram Singh (98334 66543)",
        storageSqFt: 8200,
        utilisedPct: 58.0,
        isDefault: false,
      },
      {
        code: "WH-MRT-02",
        name: "Meerut Distribution Center",
        address: "Partapur Bypass Road, Meerut, Uttar Pradesh - 250103",
        supervisor: "Priya Sharma (98667 99876)",
        storageSqFt: 6000,
        utilisedPct: 42.0,
        isDefault: false,
      },
    ],
    thresholds: [
      {
        facility: "Gurugram Regional Hub",
        code: "WH-GGN-01",
        poLimit: 75000.0,
        spikeAlertPct: 8.0,
        maxDiscountPct: 6.0,
      },
      {
        facility: "Noida Facility",
        code: "WH-NOI-03",
        poLimit: 50000.0,
        spikeAlertPct: 10.0,
        maxDiscountPct: 5.0,
      },
      {
        facility: "Meerut Distribution Center",
        code: "WH-MRT-02",
        poLimit: 40000.0,
        spikeAlertPct: 12.0,
        maxDiscountPct: 4.0,
      },
    ],
    vendors: [
      {
        id: "vnd-1",
        name: "Bharat Steel Corp",
        category: "Cold Rolled Coils, Heavy Pipes, Flanges",
        gstin: "07AAACB2041D1ZM",
        contact: "Sanjeev Verma (98234 11223)",
        email: "quotes@bharatsteel.in",
        address: "Plot 44, Industrial Area Phase II, Mayapuri, New Delhi",
        terms: "Net 30 Days",
        hub: "WH-GGN-01",
      },
      {
        id: "vnd-2",
        name: "Tata Steel Distribution",
        category: "Structural Steel & Industrial Bars",
        gstin: "07AAACT1029P1Z8",
        contact: "Mohit Khurana (98114 22331)",
        email: "sales@tatasteel.in",
        address: "Okhla Industrial Area Phase I, New Delhi",
        terms: "Net 45 Days",
        hub: "WH-GGN-01",
      },
      {
        id: "vnd-3",
        name: "Patel Industrial Supplies",
        category: "Ball Valves, Butterfly Valves, Gaskets",
        gstin: "24AAACP4912K1Z4",
        contact: "Ketan Patel (98981 33442)",
        email: "orders@patelvalves.com",
        address: "GIDC Estate, Vatva, Ahmedabad, Gujarat",
        terms: "Net 15 Days",
        hub: "WH-NOI-03",
      },
      {
        id: "vnd-4",
        name: "Ambuja Raw Materials",
        category: "Flange Couplings & Heavy Castings",
        gstin: "08AAACA7721H1Z9",
        contact: "Harish Bishnoi (98290 66551)",
        email: "rawmaterials@ambuja.co.in",
        address: "RIICO Industrial Area, Bhiwadi, Rajasthan",
        terms: "50% Advance",
        hub: "WH-NOI-03",
      },
      {
        id: "vnd-5",
        name: "Jindal Stainless Ltd",
        category: "Stainless Steel Sheets & Tubes",
        gstin: "06AAACJ8823M1Z2",
        contact: "Rajiv Jindal (98120 77884)",
        email: "commercial@jindalstainless.in",
        address: "Sector 18, Udyog Vihar, Gurugram, Haryana",
        terms: "Net 30 Days",
        hub: "WH-GGN-01",
      },
    ],
    customers: [
      {
        id: "cust-1",
        name: "Rajesh Traders",
        contact: "Rajesh Kumar",
        city: "Lucknow, UP",
        gstin: "09AABCR1234F1Z5",
        creditLimit: 500000.0,
        distanceKm: 460,
        status: "Verified Active",
      },
      {
        id: "cust-2",
        name: "Sharma Engineering",
        contact: "Praveen Sharma",
        city: "Jaipur, RJ",
        gstin: "08AABCS5678G2Z1",
        creditLimit: 800000.0,
        distanceKm: 268,
        status: "Verified Active",
      },
      {
        id: "cust-3",
        name: "Gupta Fasteners Co",
        contact: "Anil Gupta",
        city: "Kanpur, UP",
        gstin: "09AABCG9012H3Z7",
        creditLimit: 350000.0,
        distanceKm: 420,
        status: "Verified Active",
      },
    ],
    inventory: [
      {
        id: "inv-1",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-VALVE-90",
        description: "90° Industrial Ball Valve",
        category: "High-Pressure Valves",
        available: 570,
        buffer: 20,
        reorderPoint: 50,
        landedCost: 120.0,
        catalogPrice: 240.0,
        status: "Surplus Available",
      },
      {
        id: "inv-2",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-PIPE-100",
        description: "Seamless Steel Pipe 100mm",
        category: "Piping & Tubing",
        available: 305,
        buffer: 50,
        reorderPoint: 80,
        landedCost: 560.0,
        catalogPrice: 1975.0,
        status: "Healthy Stock",
      },
      {
        id: "inv-3",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        category: "Industrial Fittings",
        available: 420,
        buffer: 60,
        reorderPoint: 120,
        landedCost: 160.0,
        catalogPrice: 340.0,
        status: "Healthy Stock",
      },
      {
        id: "inv-4",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-GSK-30",
        description: "Industrial Gasket 30mm",
        category: "Seals & Packings",
        available: 1200,
        buffer: 150,
        reorderPoint: 300,
        landedCost: 45.0,
        catalogPrice: 95.0,
        status: "Healthy Stock",
      },
      {
        id: "inv-5",
        facilityCode: "WH-GGN-01",
        facility: "Gurugram Regional Hub",
        sku: "IND-SS-SHEET",
        description: "Stainless Steel Sheet 2mm",
        category: "Raw Materials",
        available: 85,
        buffer: 15,
        reorderPoint: 30,
        landedCost: 1450.0,
        catalogPrice: 2600.0,
        status: "Healthy Stock",
      },
      {
        id: "inv-6",
        facilityCode: "WH-NOI-03",
        facility: "Noida Facility",
        sku: "IND-VALVE-90",
        description: "90° Industrial Ball Valve",
        category: "High-Pressure Valves",
        available: 38,
        buffer: 20,
        reorderPoint: 50,
        landedCost: 120.0,
        catalogPrice: 240.0,
        status: "Below Reorder Point",
      },
      {
        id: "inv-7",
        facilityCode: "WH-NOI-03",
        facility: "Noida Facility",
        sku: "IND-CRS-200",
        description: "Cold Rolled Steel Coil",
        category: "Raw Materials",
        available: 12,
        buffer: 10,
        reorderPoint: 25,
        landedCost: 1240.0,
        catalogPrice: 1975.0,
        status: "Near Buffer",
      },
      {
        id: "inv-8",
        facilityCode: "WH-MRT-02",
        facility: "Meerut Distribution Center",
        sku: "IND-FLNG-50",
        description: "Flange Coupling 50mm",
        category: "Industrial Fittings",
        available: 600,
        requiredForOrder: 1000,
        buffer: 100,
        reorderPoint: 200,
        landedCost: 160.0,
        catalogPrice: 340.0,
        status: "Order Shortfall",
      },
    ],
    purchaseOrders: [
      {
        id: "#PO-398",
        vendor: "Tata Steel Distribution",
        material: "IND-CRS-200",
        units: 300,
        unitPrice: 1240.0,
        total: 372000.0,
        facility: "WH-NOI-03",
        createdBy: "Amit Verma",
        creatorId: "usr-5",
        status: "Approved",
        invoice: "INV-TST-20261108",
        carrier: "DL-2609847321 (Delhivery Freight)",
        estArrival: "15-Nov-2026",
      },
      {
        id: "#PO-401",
        vendor: "Patel Industrial Supplies",
        material: "IND-VALVE-90",
        units: 200,
        unitPrice: 190.0,
        total: 38000.0,
        facility: "WH-NOI-03",
        createdBy: "Vikram Singh",
        creatorId: "usr-4",
        status: "Approved",
        invoice: "INV-PIS-4410",
        carrier: "BB-CRG-77021 (BlueDart Cargo)",
        estArrival: "18-Nov-2026",
      },
      {
        id: "#PO-402",
        vendor: "Bharat Steel Corp",
        material: "IND-PIPE-100",
        units: 150,
        unitPrice: 565.0,
        total: 85000.0,
        facility: "WH-NOI-03",
        createdBy: "Vikram Singh",
        creatorId: "usr-4",
        reviewer: "Arjun Mehta",
        reviewerId: "usr-2",
        status: "Awaiting Approval",
        invoice: "Pending Approval",
        carrier: "Awaiting Dispatch",
        estArrival: "TBD",
      },
      {
        id: "#PO-405",
        vendor: "Ambuja Raw Materials",
        material: "IND-FLNG-50",
        units: 400,
        unitPrice: 160.0,
        total: 64000.0,
        facility: "WH-NOI-03",
        createdBy: "Arjun Mehta",
        creatorId: "usr-2",
        reviewer: "Ramesh Gupta",
        reviewerId: "usr-1",
        status: "Escalated",
        invoice: "Pending Approval",
        carrier: "Awaiting Dispatch",
        estArrival: "TBD",
        escalationReason:
          "Maker-checker violation: Creator cannot self-approve. Escalated to Owner.",
      },
      {
        id: "#PO-390",
        vendor: "Jindal Stainless Ltd",
        material: "IND-SS-SHEET",
        units: 100,
        unitPrice: 1450.0,
        total: 145000.0,
        facility: "WH-GGN-01",
        createdBy: "Amit Verma",
        creatorId: "usr-5",
        status: "Received",
        invoice: "INV-JSL-88012",
        carrier: "DL-2601239087 (Delhivery Freight)",
        estArrival: "Delivered",
      },
    ],
    transportOrders: [
      {
        id: "#TO-210",
        category: "Inter-Warehouse",
        origin: "WH-GGN-01 (Gurugram)",
        originCode: "WH-GGN-01",
        destination: "WH-MRT-02 (Meerut)",
        destinationCode: "WH-MRT-02",
        sku: "IND-VALVE-90",
        units: 400,
        freight: 4500.0,
        carrier: "Delhivery Freight",
        status: "In Transit",
      },
      {
        id: "#SO-904",
        category: "Customer Consignment",
        origin: "WH-MRT-02 (Meerut)",
        originCode: "WH-MRT-02",
        destination: "Rajesh Traders, Lucknow",
        destinationCode: "LUCKNOW-CUST",
        sku: "IND-FLNG-50",
        units: 600,
        freight: 6200.0,
        carrier: "BlueDart Cargo",
        status: "Dispatched",
      },
      {
        id: "#TO-215",
        category: "Inter-Warehouse",
        origin: "WH-NOI-03 (Noida)",
        originCode: "WH-NOI-03",
        destination: "WH-GGN-01 (Gurugram)",
        destinationCode: "WH-GGN-01",
        sku: "IND-CRS-200",
        units: 50,
        freight: 1800.0,
        carrier: "Rivigo Freight",
        status: "Pending Dispatch",
      },
      {
        id: "#SO-910",
        category: "Customer Consignment",
        origin: "WH-GGN-01 (Gurugram)",
        originCode: "WH-GGN-01",
        destination: "Sharma Engineering, Jaipur",
        destinationCode: "JAIPUR-CUST",
        sku: "IND-PIPE-100",
        units: 120,
        freight: 8375.0,
        carrier: "Delhivery Freight",
        status: "Delivered",
      },
    ],
    quotations: [
      {
        id: "#SQ-118",
        customer: "Rajesh Traders, Lucknow",
        customerId: "cust-1",
        sku: "IND-FLNG-50",
        units: 250,
        materialCost: 85000.0,
        freightCost: 5520.0,
        grossValue: 90520.0,
        discountPct: 8.0,
        discountAmount: 6800.0,
        netValue: 83720.0,
        originCode: "WH-MRT-02",
        createdBy: "Priya Sharma",
        creatorId: "usr-7",
        status: "Awaiting Manager Sign-Off",
      },
      {
        id: "#SQ-114",
        customer: "Sharma Engineering, Jaipur",
        customerId: "cust-2",
        sku: "IND-PIPE-100",
        units: 120,
        grossValue: 237000.0,
        discountPct: 3.0,
        netValue: 229890.0,
        originCode: "WH-GGN-01",
        createdBy: "Priya Sharma",
        creatorId: "usr-7",
        status: "Auto-Approved (In Stock)",
      },
      {
        id: "#SQ-109",
        customer: "Gupta Fasteners, Kanpur",
        customerId: "cust-3",
        sku: "IND-VALVE-90",
        units: 80,
        grossValue: 19200.0,
        discountPct: 4.0,
        netValue: 18432.0,
        originCode: "WH-NOI-03",
        createdBy: "Priya Sharma",
        creatorId: "usr-7",
        status: "Order Dispatched (#SO-901)",
      },
    ],
    approvals: [
      {
        id: "#PO-402",
        type: "Purchase Order",
        value: 85000.0,
        thresholdText: "₹50,000 Limit (Noida)",
        initiator: "Vikram Singh (Inventory Mgr)",
        initiatorId: "usr-4",
        reviewer: "Arjun Mehta (Senior Mgr)",
        reviewerId: "usr-2",
        status: "Valid Sign-Off",
        state: "Pending",
      },
      {
        id: "#PO-405",
        type: "Purchase Order",
        value: 64000.0,
        thresholdText: "₹50,000 Limit (Noida)",
        initiator: "Arjun Mehta (Senior Mgr)",
        initiatorId: "usr-2",
        reviewer: "Ramesh Gupta (Business Owner)",
        reviewerId: "usr-1",
        status: "Self-Approval Prohibited",
        state: "Escalated",
      },
      {
        id: "#SQ-118",
        type: "Customer Quote",
        value: 83720.0,
        thresholdText: "4.0% Quota (Meerut)",
        initiator: "Priya Sharma (Sales Officer)",
        initiatorId: "usr-7",
        reviewer: "Arjun Mehta (Senior Mgr)",
        reviewerId: "usr-2",
        status: "Valid Sign-Off",
        state: "Pending",
      },
    ],
    alerts: [
      {
        id: "alt-1",
        type: "danger",
        title: "Price Spike • Bharat Steel Corp",
        message:
          "Vendor Bharat Steel Corp submitted quote of ₹1,420/unit for Cold Rolled Steel Coil (IND-CRS-200). Baseline is ₹1,240/unit (+14.5% surge). Breaches 10% tolerance limit.",
      },
      {
        id: "alt-2",
        type: "warn",
        title: "Low Stock • Noida Warehouse",
        message:
          "Available quantity for SKU IND-VALVE-90 (90° Industrial Ball Valve) at Noida has reached 38 units, falling below reorder threshold of 50 units.",
      },
      {
        id: "alt-3",
        type: "warn",
        title: "Approval Escalation • PO #PO-405",
        message:
          "Purchase Order #PO-405 (₹64,000) was generated by Senior Manager Arjun Mehta. Creator cannot self-approve. Escalated to Business Owner.",
      },
    ],
  };

  function loadDB() {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (!stored) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_SEED_DATA));
        return JSON.parse(JSON.stringify(INITIAL_SEED_DATA));
      }
      const parsed = JSON.parse(stored);
      // Backfill any missing collections from older seed versions
      [
        "tenants",
        "users",
        "facilities",
        "thresholds",
        "vendors",
        "customers",
        "inventory",
        "purchaseOrders",
        "transportOrders",
        "quotations",
        "approvals",
        "alerts",
      ].forEach((k) => {
        if (!Array.isArray(parsed[k])) {
          parsed[k] = JSON.parse(JSON.stringify(INITIAL_SEED_DATA[k]));
        }
      });
      return parsed;
    } catch (e) {
      console.warn("LocalStorage error, using memory fallback:", e);
      return JSON.parse(JSON.stringify(INITIAL_SEED_DATA));
    }
  }

  function saveDB(data) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    } catch (e) {
      console.error("Failed to save DB to localStorage:", e);
    }
  }

  window.FinLogixDB = {
    getAll: loadDB,
    formatINR: formatINR,
    parseINR: parseINR,

    // --- TENANTS CRUD (Level 0 Platform Admin) ---
    getTenants: function () {
      return loadDB().tenants || [];
    },
    toggleTenantStatus: function (tenantId) {
      const data = loadDB();
      const t = (data.tenants || []).find((item) => item.id === tenantId);
      if (!t) return null;
      if (t.status === "Suspended") {
        t.status = "Optimal";
        t.compliance = "Compliant";
      } else {
        t.status = "Suspended";
        t.compliance = "Access Revoked";
      }
      saveDB(data);
      return t;
    },

    // --- USERS CRUD ---
    getUsers: function () {
      return loadDB().users || [];
    },
    getUser: function (idOrEmail) {
      if (!idOrEmail) return null;
      const users = loadDB().users || [];
      return users.find(
        (u) =>
          u.id === idOrEmail || u.email === idOrEmail || u.name === idOrEmail,
      );
    },
    addUser: function (user) {
      const data = loadDB();
      user.id = nextSeqId(data.users, "usr-", 7);
      if (!user.status) user.status = "Active";
      data.users.unshift(user);
      saveDB(data);
      return user;
    },
    updateUser: function (idOrEmail, updates) {
      const data = loadDB();
      const idx = data.users.findIndex(
        (u) =>
          u.id === idOrEmail ||
          u.email === idOrEmail ||
          u.name === idOrEmail ||
          String(idOrEmail).startsWith(u.name),
      );
      if (idx !== -1) {
        data.users[idx] = { ...data.users[idx], ...updates };
        // Keep current session synced if updating the logged-in user
        const sess = this.getCurrentUser();
        if (sess && sess.id === data.users[idx].id) {
          this.setCurrentUser(data.users[idx]);
        }
        saveDB(data);
        return data.users[idx];
      }
      return null;
    },
    deleteUser: function (id) {
      const data = loadDB();
      const initialLen = data.users.length;
      data.users = data.users.filter((u) => u.id !== id && u.email !== id);
      saveDB(data);
      return data.users.length < initialLen;
    },

    // --- FACILITIES / WAREHOUSES CRUD ---
    getFacilities: function () {
      return loadDB().facilities || [];
    },
    addFacility: function (facInput) {
      const data = loadDB();
      if (!data.facilities) data.facilities = [];
      const code = (
        facInput.code || nextSeqId(data.facilities, "WH-NEW-", 10)
      ).toUpperCase();
      const newFac = {
        code: code,
        name: facInput.name || "New Distribution Hub",
        address: facInput.address || "Industrial Logistics Park",
        supervisor: facInput.supervisor || "Unassigned",
        storageSqFt: parseInt(facInput.storageSqFt, 10) || 5000,
        utilisedPct: 0.0,
        isDefault: false,
      };
      data.facilities.push(newFac);
      data.thresholds.push({
        facility: newFac.name,
        code: newFac.code,
        poLimit: 50000.0,
        spikeAlertPct: 10.0,
        maxDiscountPct: 5.0,
      });
      saveDB(data);
      return newFac;
    },

    // --- VENDORS CRUD ---
    getVendors: function () {
      return loadDB().vendors || [];
    },
    addVendor: function (vendor) {
      const data = loadDB();
      vendor.id = nextSeqId(data.vendors, "vnd-", 5);
      data.vendors.push(vendor);
      saveDB(data);
      return vendor;
    },
    deleteVendor: function (id) {
      const data = loadDB();
      const initialLen = data.vendors.length;
      data.vendors = data.vendors.filter((v) => v.id !== id && v.name !== id);
      saveDB(data);
      return data.vendors.length < initialLen;
    },

    // --- CUSTOMERS CRUD (Fixed Missing Methods) ---
    getCustomers: function () {
      return loadDB().customers || [];
    },
    addCustomer: function (cust) {
      const data = loadDB();
      cust.id = nextSeqId(data.customers, "cust-", 3);
      if (!cust.distanceKm) cust.distanceKm = 320;
      if (!cust.status) cust.status = "Verified Active";
      data.customers.unshift(cust);
      saveDB(data);
      return cust;
    },
    deleteCustomer: function (id) {
      const data = loadDB();
      const initialLen = data.customers.length;
      data.customers = data.customers.filter((c) => c.id !== id);
      saveDB(data);
      return data.customers.length < initialLen;
    },

    // --- THRESHOLDS & FINANCE MARGIN PROTECTION ---
    getThresholds: function () {
      return loadDB().thresholds || [];
    },
    getFacilityThreshold: function (facilityCode) {
      return (
        (loadDB().thresholds || []).find((t) => t.code === facilityCode) || null
      );
    },
    updateThreshold: function (code, updates) {
      const data = loadDB();
      const idx = data.thresholds.findIndex((t) => t.code === code);
      if (idx !== -1) {
        if (updates.poLimit !== undefined)
          updates.poLimit = parseINR(updates.poLimit);
        if (updates.spikeAlertPct !== undefined)
          updates.spikeAlertPct =
            parseFloat(String(updates.spikeAlertPct).replace("%", "")) || 10.0;
        if (updates.maxDiscountPct !== undefined)
          updates.maxDiscountPct =
            parseFloat(String(updates.maxDiscountPct).replace("%", "")) || 5.0;
        data.thresholds[idx] = { ...data.thresholds[idx], ...updates };
        saveDB(data);
        return data.thresholds[idx];
      }
      return null;
    },
    resolvePriceSpike: function (sku, newSellingPrice) {
      const data = loadDB();
      (data.inventory || []).forEach((item) => {
        if (item.sku === sku) {
          item.catalogPrice = parseINR(newSellingPrice);
        }
      });
      data.alerts = (data.alerts || []).filter((a) => a.id !== "alt-1");
      saveDB(data);
      return true;
    },

    // --- INVENTORY CRUD ---
    getInventory: function (facilityCode) {
      const items = loadDB().inventory || [];
      if (!facilityCode) return items;
      return items.filter((i) => i.facilityCode === facilityCode);
    },
    updateInventoryItem: function (sku, facilityCode, updates) {
      const data = loadDB();
      const idx = data.inventory.findIndex(
        (i) =>
          i.sku === sku && (!facilityCode || i.facilityCode === facilityCode),
      );
      if (idx !== -1) {
        data.inventory[idx] = { ...data.inventory[idx], ...updates };
        saveDB(data);
        return data.inventory[idx];
      }
      return null;
    },

    // --- PURCHASE ORDERS & PROCUREMENT TRANSACTIONS ---
    getOrders: function () {
      return loadDB().purchaseOrders || [];
    },
    getOrder: function (id) {
      return (loadDB().purchaseOrders || []).find((o) => o.id === id);
    },
    createPO: function (poInput, creatorUser) {
      const data = loadDB();
      const poId = nextSeqId(data.purchaseOrders, "#PO-", 405);
      const units = parseInt(poInput.units, 10) || 100;
      const unitPrice = parseINR(poInput.unitPrice) || 100;
      const totalAmount = units * unitPrice;
      const facilityCode = String(poInput.facility || "WH-NOI-03")
        .split(" ")[0]
        .trim();

      const thresh = (data.thresholds || []).find(
        (t) => t.code === facilityCode,
      ) || { poLimit: 50000.0, spikeAlertPct: 10.0 };
      const requiresApproval = totalAmount > thresh.poLimit;
      const user = creatorUser || this.getCurrentUser();
      const isLevel2Creator = user && user.level === 2;

      const newPO = {
        id: poId,
        vendor: poInput.vendor || "Bharat Steel Corp",
        material: poInput.material || "IND-PIPE-100",
        units: units,
        unitPrice: unitPrice,
        total: totalAmount,
        facility: facilityCode,
        createdBy: user ? user.name : "Vikram Singh",
        creatorId: user ? user.id : "usr-4",
        reviewer: isLevel2Creator ? "Ramesh Gupta" : "Arjun Mehta",
        reviewerId: isLevel2Creator ? "usr-1" : "usr-2",
        status: requiresApproval
          ? isLevel2Creator
            ? "Escalated"
            : "Awaiting Approval"
          : "Approved",
        invoice: poInput.invoice || "Pending",
        carrier: poInput.carrier || "Awaiting Dispatch",
        estArrival: poInput.estArrival || "TBD",
      };

      data.purchaseOrders.unshift(newPO);

      if (requiresApproval) {
        data.approvals.unshift({
          id: poId,
          type: "Purchase Order",
          value: totalAmount,
          thresholdText: `${formatINR(thresh.poLimit, false)} Limit (${facilityCode})`,
          initiator: `${newPO.createdBy}`,
          initiatorId: newPO.creatorId,
          reviewer: isLevel2Creator
            ? "Ramesh Gupta (Business Owner)"
            : "Arjun Mehta (Senior Mgr)",
          reviewerId: isLevel2Creator ? "usr-1" : "usr-2",
          status: isLevel2Creator
            ? "Self-Approval Prohibited"
            : "Valid Sign-Off",
          state: isLevel2Creator ? "Escalated" : "Pending",
        });
      }

      saveDB(data);
      return newPO;
    },
    receivePO: function (poId, receiptDocName, receiptNotes) {
      const data = loadDB();
      const po = (data.purchaseOrders || []).find((o) => o.id === poId);
      if (!po) return null;
      po.status = "Received";
      po.estArrival = "Delivered";
      if (receiptDocName) po.invoice = receiptDocName;
      if (receiptNotes) po.receiptNotes = receiptNotes;

      const item = (data.inventory || []).find(
        (i) => i.sku === po.material && i.facilityCode === po.facility,
      );
      if (item) {
        item.available = (Number(item.available) || 0) + Number(po.units);
        if (item.available >= item.reorderPoint) {
          item.status = "Healthy Stock";
        }
      } else {
        data.inventory.push({
          id: nextSeqId(data.inventory, "inv-", 8),
          facilityCode: po.facility,
          facility: po.facility,
          sku: po.material,
          description: po.material,
          category: "Procured Stock",
          available: Number(po.units),
          buffer: 20,
          reorderPoint: 50,
          landedCost: po.unitPrice,
          catalogPrice: Math.round(po.unitPrice * 1.4),
          status: "Healthy Stock",
        });
      }
      saveDB(data);
      return po;
    },
    cancelPO: function (poId, reason) {
      const data = loadDB();
      const po = (data.purchaseOrders || []).find((o) => o.id === poId);
      if (!po) return null;
      po.status = "Cancelled";
      po.cancelReason = reason || "Cancelled by Procurement Officer";
      po.estArrival = "Cancelled";
      data.approvals = (data.approvals || []).filter((a) => a.id !== poId);
      saveDB(data);
      return po;
    },
    deleteOrder: function (id) {
      const data = loadDB();
      const initialLen = data.purchaseOrders.length;
      data.purchaseOrders = data.purchaseOrders.filter((o) => o.id !== id);
      data.approvals = data.approvals.filter((a) => a.id !== id);
      saveDB(data);
      return data.purchaseOrders.length < initialLen;
    },

    // --- TRANSPORT ORDERS CRUD ---
    getTransportOrders: function () {
      return loadDB().transportOrders || [];
    },
    addTransportOrder: function (order) {
      const data = loadDB();
      if (!order.id) {
        order.id = nextSeqId(data.transportOrders, "#TO-", 215);
      }
      if (!order.origin || !String(order.origin).trim()) {
        throw new Error(
          "Rule 3 Violation: Source Warehouse is mandatory for all Transport Orders.",
        );
      }
      order.freight = parseINR(order.freight);
      data.transportOrders.unshift(order);
      saveDB(data);
      return order;
    },
    deleteTransportOrder: function (orderRef) {
      const data = loadDB();
      const initialLen = data.transportOrders.length;
      data.transportOrders = data.transportOrders.filter(
        (o) => o.id !== orderRef,
      );
      saveDB(data);
      return data.transportOrders.length < initialLen;
    },
    updateTransportOrderStatus: function (orderRef, newStatus, carrier) {
      const data = loadDB();
      const order = (data.transportOrders || []).find((o) => o.id === orderRef);
      if (!order) return null;
      order.status = newStatus;
      if (carrier) order.carrier = carrier;
      saveDB(data);
      return order;
    },

    // --- SALES QUOTATIONS & COMMERCIAL DISCOUNTS ---
    getQuotations: function () {
      return loadDB().quotations || [];
    },
    createSalesQuote: function (quoteInput, creatorUser) {
      const data = loadDB();
      const quoteId = nextSeqId(data.quotations, "#SQ-", 118);
      const originCode = String(quoteInput.originCode || "WH-MRT-02")
        .split(" ")[0]
        .trim();
      const discountPct =
        parseFloat(String(quoteInput.discountPct).replace("%", "")) || 0;
      const gross = parseINR(quoteInput.grossValue) || 90520.0;
      const materialCost = parseINR(quoteInput.materialCost) || 85000.0;
      const discountAmount = (materialCost * discountPct) / 100;
      const net = gross - discountAmount;

      const thresh = (data.thresholds || []).find(
        (t) => t.code === originCode,
      ) || { maxDiscountPct: 4.0 };
      const requiresApproval = discountPct > thresh.maxDiscountPct;
      const user = creatorUser || this.getCurrentUser();
      const isLevel2Creator = user && user.level === 2;

      const newQuote = {
        id: quoteId,
        customer: quoteInput.customer || "Rajesh Traders, Lucknow",
        customerId: quoteInput.customerId || "cust-1",
        sku: quoteInput.sku || "IND-FLNG-50",
        units: parseInt(quoteInput.units, 10) || 250,
        materialCost: materialCost,
        freightCost: parseINR(quoteInput.freightCost) || 5520.0,
        grossValue: gross,
        discountPct: discountPct,
        discountAmount: discountAmount,
        netValue: net,
        originCode: originCode,
        createdBy: user ? user.name : "Priya Sharma",
        creatorId: user ? user.id : "usr-7",
        status: requiresApproval
          ? "Awaiting Manager Sign-Off"
          : "Auto-Approved (In Stock)",
      };

      data.quotations.unshift(newQuote);

      if (requiresApproval) {
        data.approvals.unshift({
          id: quoteId,
          type: "Customer Quote",
          value: net,
          thresholdText: `${thresh.maxDiscountPct.toFixed(1)}% Quota (${originCode})`,
          initiator: newQuote.createdBy,
          initiatorId: newQuote.creatorId,
          reviewer: isLevel2Creator
            ? "Ramesh Gupta (Business Owner)"
            : "Arjun Mehta (Senior Mgr)",
          reviewerId: isLevel2Creator ? "usr-1" : "usr-2",
          status: isLevel2Creator
            ? "Self-Approval Prohibited"
            : "Valid Sign-Off",
          state: isLevel2Creator ? "Escalated" : "Pending",
        });
      }

      saveDB(data);
      return newQuote;
    },
    dispatchSalesOrder: function (quoteId, carrier = "BlueDart Cargo") {
      const data = loadDB();
      const quote =
        (data.quotations || []).find((q) => q.id === quoteId) ||
        data.quotations[0];
      if (!quote) throw new Error(`Quote ${quoteId} not found.`);

      const stock = (data.inventory || []).find(
        (i) => i.sku === quote.sku && i.facilityCode === quote.originCode,
      );
      if (stock) {
        if (stock.available < quote.units) {
          throw new Error(
            `Rule 6 Guard: Insufficient stock for ${quote.sku} at ${quote.originCode}. Available: ${stock.available}, Required: ${quote.units}`,
          );
        }
        stock.available -= quote.units;
        if (stock.available < stock.reorderPoint) {
          stock.status = "Below Reorder Point";
        }
      }

      const soId = nextSeqId(data.transportOrders, "#SO-", 910);
      quote.status = `Order Dispatched (${soId})`;

      const transportOrder = {
        id: soId,
        category: "Customer Consignment",
        origin: `${quote.originCode} (${stock ? stock.facility : "Warehouse"})`,
        originCode: quote.originCode,
        destination: quote.customer,
        destinationCode: "CUST-ADDR",
        sku: quote.sku,
        units: quote.units,
        freight: quote.freightCost || 5520.0,
        carrier: carrier,
        status: "Dispatched",
      };

      data.transportOrders.unshift(transportOrder);
      saveDB(data);
      return { quote, transportOrder };
    },
    deleteQuotation: function (quoteNum) {
      const data = loadDB();
      const initialLen = data.quotations.length;
      data.quotations = data.quotations.filter((q) => q.id !== quoteNum);
      data.approvals = data.approvals.filter((a) => a.id !== quoteNum);
      saveDB(data);
      return data.quotations.length < initialLen;
    },

    // --- SHORTFALL RESOLUTION (BUY VS DIRECT TRANSFER) ---
    resolveShortfall: function (sku, destinationCode, routeType, units = 400) {
      const data = loadDB();
      let createdEntity = null;

      if (routeType === "transfer") {
        const sourceItem = (data.inventory || []).find(
          (i) => i.sku === sku && i.facilityCode === "WH-GGN-01",
        );
        if (sourceItem) {
          if (sourceItem.available < units) {
            throw new Error(
              `Rule 6 Guard: Insufficient surplus stock at WH-GGN-01 (${sourceItem.available} available).`,
            );
          }
          sourceItem.available -= units;
        }
        const destItem = (data.inventory || []).find(
          (i) => i.sku === sku && i.facilityCode === destinationCode,
        );
        if (destItem) {
          destItem.available += units;
          destItem.status = "Replenished via Transfer";
        }
        const transferOrder = {
          id: nextSeqId(data.transportOrders, "#TO-", 215),
          category: "Inter-Warehouse",
          origin: "WH-GGN-01 (Gurugram Regional Hub)",
          originCode: "WH-GGN-01",
          destination: `${destinationCode} (Distribution Center)`,
          destinationCode: destinationCode,
          sku: sku,
          units: units,
          freight: 4500.0,
          carrier: "Delhivery Freight",
          status: "In Transit",
        };
        data.transportOrders.unshift(transferOrder);
        createdEntity = transferOrder;
      } else {
        const destItem = (data.inventory || []).find(
          (i) => i.sku === sku && i.facilityCode === destinationCode,
        );
        if (destItem) {
          destItem.status = "PO Issued (+400 Inbound)";
        }
        const poId = nextSeqId(data.purchaseOrders, "#PO-", 405);
        const po = {
          id: poId,
          vendor: "Patel Industrial Supplies",
          material: sku,
          units: units,
          unitPrice: 115.0,
          total: units * 115.0,
          facility: destinationCode,
          createdBy: "Vikram Singh",
          creatorId: "usr-4",
          status: "Approved",
          invoice: "Pending Vendor Invoice",
          carrier: "Delhivery Freight",
          estArrival: "6 Business Days",
        };
        data.purchaseOrders.unshift(po);
        createdEntity = po;
      }

      saveDB(data);
      return createdEntity;
    },

    // --- APPROVALS DESK & MAKER-CHECKER ENFORCEMENT ---
    getApprovals: function () {
      return loadDB().approvals || [];
    },
    canApprove: function (approvalItem, currentUser) {
      if (!approvalItem || !currentUser)
        return { allowed: false, reason: "Missing user context" };

      const isCreator =
        (approvalItem.initiatorId &&
          approvalItem.initiatorId === currentUser.id) ||
        (approvalItem.initiator &&
          approvalItem.initiator
            .toLowerCase()
            .includes(currentUser.name.toLowerCase()));

      if (isCreator) {
        return {
          allowed: false,
          isSelfApproval: true,
          reason: `Maker-Checker Rule (created_by != approved_by): ${currentUser.name} cannot approve their own request. Escalated to Business Owner.`,
        };
      }

      if (currentUser.level === 1) {
        return {
          allowed: true,
          reason: "Business Owner (Level 1) Executive Sign-Off",
        };
      }
      if (currentUser.level === 2) {
        if (approvalItem.state === "Escalated") {
          return {
            allowed: false,
            isSelfApproval: true,
            reason:
              "Escalated to Level 1 (Business Owner Ramesh Gupta) due to Level 2 Maker-Checker conflict.",
          };
        }
        return { allowed: true, reason: "Level 2 Managerial Sign-Off" };
      }
      return {
        allowed: false,
        reason: `Insufficient authority: ${currentUser.name} is Level 3 (Requires Level 1 or 2)`,
      };
    },
    updateApprovalStatus: function (refNum, status, approverUser) {
      const data = loadDB();
      const appr = (data.approvals || []).find((a) => a.id === refNum);
      if (!appr) return null;

      if (approverUser && status === "Approved") {
        const check = this.canApprove(appr, approverUser);
        if (!check.allowed) {
          throw new Error(check.reason);
        }
      }

      appr.state = status;
      appr.status = status;

      if (refNum.startsWith("#PO")) {
        const po = (data.purchaseOrders || []).find((p) => p.id === refNum);
        if (po) po.status = status;
      } else if (refNum.startsWith("#SQ")) {
        const sq = (data.quotations || []).find((q) => q.id === refNum);
        if (sq) sq.status = status === "Approved" ? "Approved" : "Rejected";
      }

      saveDB(data);
      return appr;
    },

    // --- ACTIVE USER SESSION STATE ---
    getCurrentUser: function () {
      try {
        const sess = localStorage.getItem(SESSION_KEY);
        if (sess) return JSON.parse(sess);
      } catch (e) {
        console.warn("Session retrieval error:", e);
      }
      return INITIAL_SEED_DATA.users[0];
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

    // --- RESET DATABASE ---
    reset: function () {
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_SEED_DATA));
        localStorage.removeItem("finlogix_active_customer");
        localStorage.removeItem("finlogix_cart");
        if (window.showToast) {
          window.showToast(
            "Demo database restored to clean seed state.",
            "info",
          );
        }
        setTimeout(() => {
          window.location.reload();
        }, 450);
      } catch (e) {
        console.error("Failed to reset DB:", e);
      }
    },
  };

  document.addEventListener("DOMContentLoaded", () => {
    loadDB();
    const resetBtn = document.getElementById("btn-reset-db");
    if (resetBtn) {
      resetBtn.addEventListener("click", (e) => {
        e.preventDefault();
        window.FinLogixDB.reset();
      });
    }
  });
})();
