/**
 * FinLogix — LocalStorage Mock Database Engine
 * Persistent client-side demo state across pages and reloads.
 */
(function() {
  'use strict';

  const STORAGE_KEY = 'finlogix_db';

  const INITIAL_SEED_DATA = {
    users: [
      {
        id: 'usr-1',
        name: 'Ramesh Gupta',
        email: 'ramesh@rameshlogistics.in',
        phone: '+91 98111 00001',
        department: 'Executive Management',
        roles: ['Business Owner'],
        authorityLevel: 'Level 1 (Full Owner)',
        facilities: ['All Facilities'],
        status: 'Active'
      },
      {
        id: 'usr-2',
        name: 'Arjun Mehta',
        email: 'arjun@rameshlogistics.in',
        phone: '+91 98112 44321',
        department: 'Operations Management',
        roles: ['Senior Manager', 'Inventory Manager'],
        authorityLevel: 'Level 2 (Managerial)',
        facilities: ['Noida Facility', 'Gurugram Regional Hub'],
        status: 'Active'
      },
      {
        id: 'usr-3',
        name: 'Sunita Rao',
        email: 'sunita@rameshlogistics.in',
        phone: '+91 98223 55432',
        department: 'Finance & Accounts',
        roles: ['Accountant'],
        authorityLevel: 'Level 2 (Managerial)',
        facilities: ['All Facilities'],
        status: 'Active'
      },
      {
        id: 'usr-4',
        name: 'Vikram Singh',
        email: 'vikram@rameshlogistics.in',
        phone: '+91 98334 66543',
        department: 'Warehousing & Inventory',
        roles: ['Inventory Manager'],
        authorityLevel: 'Level 3 (Operations)',
        facilities: ['WH-NOI-03 (Noida)'],
        status: 'Active'
      },
      {
        id: 'usr-5',
        name: 'Amit Verma',
        email: 'amit@rameshlogistics.in',
        phone: '+91 98445 77654',
        department: 'Vendor Procurement',
        roles: ['Procurement Officer'],
        authorityLevel: 'Level 3 (Operations)',
        facilities: ['All Facilities'],
        status: 'Active'
      },
      {
        id: 'usr-6',
        name: 'Deepak Yadav',
        email: 'deepak@rameshlogistics.in',
        phone: '+91 98556 88765',
        department: 'Dispatch & Transport',
        roles: ['Logistics Manager'],
        authorityLevel: 'Level 3 (Operations)',
        facilities: ['All Facilities'],
        status: 'Active'
      },
      {
        id: 'usr-7',
        name: 'Priya Sharma',
        email: 'priya@rameshlogistics.in',
        phone: '+91 98667 99876',
        department: 'Commercial Sales',
        roles: ['Sales Officer'],
        authorityLevel: 'Level 3 (Operations)',
        facilities: ['WH-MRT-02 (Meerut)'],
        status: 'Active'
      }
    ],
    vendors: [
      {
        id: 'vnd-1',
        name: 'Bharat Steel Corp',
        category: 'Cold Rolled Coils, Heavy Pipes, Flanges',
        gstin: '07AAACB2041D1ZM',
        contact: 'Sanjeev Verma (+91 98234 11223)',
        email: 'quotes@bharatsteel.in',
        terms: 'Net 30 Days'
      },
      {
        id: 'vnd-2',
        name: 'Tata Steel Distribution',
        category: 'Structural Steel & Industrial Bars',
        gstin: '07AAACT1029P1Z8',
        contact: 'Mohit Khurana (+91 98114 22331)',
        email: 'sales@tatasteel.in',
        terms: 'Net 45 Days'
      },
      {
        id: 'vnd-3',
        name: 'Patel Industrial Supplies',
        category: 'Ball Valves, Butterfly Valves, Gaskets',
        gstin: '24AAACP4912K1Z4',
        contact: 'Ketan Patel (+91 98981 33442)',
        email: 'orders@patelvalves.com',
        terms: 'Net 15 Days'
      },
      {
        id: 'vnd-4',
        name: 'Ambuja Raw Materials',
        category: 'Flange Couplings & Heavy Castings',
        gstin: '08AAACA7721H1Z9',
        contact: 'Harish Bishnoi (+91 98290 66551)',
        email: 'rawmaterials@ambuja.co.in',
        terms: '50% Advance'
      },
      {
        id: 'vnd-5',
        name: 'Jindal Stainless Ltd',
        category: 'Stainless Steel Sheets & Tubes',
        gstin: '06AAACJ8823M1Z2',
        contact: 'Rajiv Jindal (+91 98120 77884)',
        email: 'commercial@jindalstainless.in',
        terms: 'Net 30 Days'
      }
    ],
    thresholds: [
      {
        facility: 'Gurugram Regional Hub',
        code: 'WH-GGN-01',
        poLimit: '₹75,000',
        spikeAlert: '8.0%',
        maxDiscount: '6.0%'
      },
      {
        facility: 'Noida Facility',
        code: 'WH-NOI-03',
        poLimit: '₹50,000',
        spikeAlert: '10.0%',
        maxDiscount: '5.0%'
      },
      {
        facility: 'Meerut Distribution Center',
        code: 'WH-MRT-02',
        poLimit: '₹40,000',
        spikeAlert: '12.0%',
        maxDiscount: '4.0%'
      }
    ],
    purchaseOrders: [
      { id: '#PO-398', vendor: 'Tata Steel Distribution', material: 'IND-CRS-200', units: 300, total: '₹3,72,000', status: 'Approved' },
      { id: '#PO-401', vendor: 'Patel Industrial Supplies', material: 'IND-VALVE-90', units: 200, total: '₹38,000', status: 'Approved' },
      { id: '#PO-402', vendor: 'Bharat Steel Corp', material: 'IND-PIPE-100', units: 150, total: '₹85,000', status: 'Awaiting Approval' },
      { id: '#PO-405', vendor: 'Ambuja Raw Materials', material: 'IND-FLNG-50', units: 400, total: '₹64,000', status: 'Escalated' },
      { id: '#PO-390', vendor: 'Jindal Stainless Ltd', material: 'IND-SS-SHEET', units: 100, total: '₹1,45,000', status: 'Received' }
    ]
  };

  function loadDB() {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (!stored) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_SEED_DATA));
        return JSON.parse(JSON.stringify(INITIAL_SEED_DATA));
      }
      return JSON.parse(stored);
    } catch (e) {
      console.warn('LocalStorage error, using memory fallback', e);
      return JSON.parse(JSON.stringify(INITIAL_SEED_DATA));
    }
  }

  function saveDB(data) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    } catch (e) {
      console.error('Failed to write to localStorage', e);
    }
  }

  window.FinLogixDB = {
    getAll: loadDB,

    getUsers: function() {
      return loadDB().users || [];
    },

    addUser: function(user) {
      const data = loadDB();
      user.id = 'usr-' + (data.users.length + 1);
      data.users.unshift(user);
      saveDB(data);
      return user;
    },

    getVendors: function() {
      return loadDB().vendors || [];
    },

    addVendor: function(vendor) {
      const data = loadDB();
      vendor.id = 'vnd-' + (data.vendors.length + 1);
      data.vendors.push(vendor);
      saveDB(data);
      return vendor;
    },

    getThresholds: function() {
      return loadDB().thresholds || [];
    },

    updateThreshold: function(code, updates) {
      const data = loadDB();
      const index = data.thresholds.findIndex(t => t.code === code);
      if (index !== -1) {
        data.thresholds[index] = { ...data.thresholds[index], ...updates };
        saveDB(data);
      }
    },

    getOrders: function() {
      return loadDB().purchaseOrders || [];
    },

    updateOrderStatus: function(poNum, status) {
      const data = loadDB();
      const order = data.purchaseOrders.find(o => o.id === poNum);
      if (order) {
        order.status = status;
        saveDB(data);
      }
    },

    reset: function() {
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_SEED_DATA));
        if (window.showToast) {
          window.showToast('Demo database restored to default seed state.', 'info');
        }
        setTimeout(() => {
          window.location.reload();
        }, 600);
      } catch (e) {
        console.error(e);
      }
    }
  };

  // Wire up Reset Demo Data button if present on page
  document.addEventListener('DOMContentLoaded', () => {
    loadDB();
    const resetBtn = document.getElementById('btn-reset-db');
    if (resetBtn) {
      resetBtn.addEventListener('click', (e) => {
        e.preventDefault();
        window.FinLogixDB.reset();
      });
    }
  });
})();
