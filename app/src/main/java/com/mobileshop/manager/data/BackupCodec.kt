package com.mobileshop.manager.data

import com.mobileshop.manager.util.Json
import com.mobileshop.manager.util.JsonException

class BackupException(message: String) : Exception(message)

/**
 * Turns all shop data into a `.json` backup file and back. Decoding checks every record before
 * anything is returned, so a damaged or foreign file is rejected without touching the database.
 */
object BackupCodec {
    const val APP = "MobileShopManager"
    const val FORMAT_VERSION = 7

    fun encode(data: BackupData, exportedAt: Long): String {
        val root = linkedMapOf<String, Any?>(
            "app" to APP,
            "formatVersion" to FORMAT_VERSION.toLong(),
            "exportedAt" to exportedAt,
            "products" to data.products.map { p ->
                linkedMapOf<String, Any?>(
                    "id" to p.id, "brand" to p.brand, "model" to p.model, "ramGb" to p.ramGb, "storageGb" to p.storageGb,
                    "colour" to p.colour, "imei1" to p.imei1, "imei2" to p.imei2,
                    "purchasePrice" to p.purchasePrice, "sellingPrice" to p.sellingPrice, "quantity" to p.quantity,
                    "createdAt" to p.createdAt, "updatedAt" to p.updatedAt,
                    "partnerName" to p.partnerName, "partnerCapital" to p.partnerCapital, "partnerSharePct" to p.partnerSharePct
                )
            },
            "sales" to data.sales.map { s ->
                linkedMapOf<String, Any?>(
                    "id" to s.id, "productId" to s.productId, "itemLabel" to s.itemLabel, "imei1" to s.imei1, "imei2" to s.imei2,
                    "customerName" to s.customerName, "customerPhone" to s.customerPhone, "quantity" to s.quantity,
                    "unitCost" to s.unitCost, "unitPrice" to s.unitPrice, "amountPaid" to s.amountPaid, "soldAt" to s.soldAt,
                    "note" to s.note, "voided" to s.voided, "voidedAt" to s.voidedAt, "createdAt" to s.createdAt,
                    "partnerName" to s.partnerName, "partnerCapital" to s.partnerCapital, "partnerSharePct" to s.partnerSharePct,
                    "partyId" to s.partyId, "returnedQty" to s.returnedQty, "invoiceId" to s.invoiceId
                )
            },
            "purchases" to data.purchases.map { p ->
                linkedMapOf<String, Any?>(
                    "id" to p.id, "productId" to p.productId, "itemLabel" to p.itemLabel, "imei1" to p.imei1, "imei2" to p.imei2,
                    "supplierName" to p.supplierName, "supplierPhone" to p.supplierPhone, "quantity" to p.quantity,
                    "unitCost" to p.unitCost, "purchasedAt" to p.purchasedAt, "note" to p.note, "createdAt" to p.createdAt,
                    "partnerName" to p.partnerName, "partnerCapital" to p.partnerCapital, "partnerSharePct" to p.partnerSharePct,
                    "partyId" to p.partyId, "amountPaid" to p.amountPaid, "voided" to p.voided, "voidedAt" to p.voidedAt
                )
            },
            "partners" to data.partners.map { p ->
                linkedMapOf<String, Any?>("id" to p.id, "name" to p.name, "createdAt" to p.createdAt)
            },
            "accounts" to data.accounts.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "name" to a.name, "type" to a.type, "openingBalance" to a.openingBalance, "createdAt" to a.createdAt)
            },
            "parties" to data.parties.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "kind" to a.kind, "name" to a.name, "phone" to a.phone, "openingBalance" to a.openingBalance, "createdAt" to a.createdAt)
            },
            "expenses" to data.expenses.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "category" to a.category, "amount" to a.amount, "accountId" to a.accountId, "note" to a.note, "spentAt" to a.spentAt, "createdAt" to a.createdAt, "voided" to a.voided, "voidedAt" to a.voidedAt)
            },
            "distributions" to data.distributions.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "partnerName" to a.partnerName, "monthStart" to a.monthStart, "amount" to a.amount, "accountId" to a.accountId, "paidAt" to a.paidAt, "createdAt" to a.createdAt, "voided" to a.voided, "voidedAt" to a.voidedAt)
            },
            "shopProfile" to data.shopProfile?.let { s ->
                linkedMapOf<String, Any?>("name" to s.name, "owner" to s.owner, "address" to s.address, "phone" to s.phone, "whatsapp" to s.whatsapp, "ntn" to s.ntn, "footer" to s.footer)
            },
            "investors" to data.investors.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "name" to a.name, "phone" to a.phone, "createdAt" to a.createdAt)
            },
            "capitalEntries" to data.capitalEntries.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "investorId" to a.investorId, "kind" to a.kind, "amount" to a.amount, "accountId" to a.accountId, "effectiveAt" to a.effectiveAt, "description" to a.description, "createdAt" to a.createdAt, "voided" to a.voided, "voidedAt" to a.voidedAt)
            },
            "investorPayouts" to data.investorPayouts.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "investorId" to a.investorId, "monthStart" to a.monthStart, "amount" to a.amount, "accountId" to a.accountId, "paidAt" to a.paidAt, "createdAt" to a.createdAt, "voided" to a.voided, "voidedAt" to a.voidedAt)
            },
            "saleReturns" to data.saleReturns.map { a ->
                linkedMapOf<String, Any?>("id" to a.id, "saleId" to a.saleId, "quantity" to a.quantity, "refundAmount" to a.refundAmount, "reason" to a.reason, "returnedAt" to a.returnedAt, "createdAt" to a.createdAt)
            },
            "payments" to data.payments.map { a ->
                linkedMapOf<String, Any?>(
                    "id" to a.id, "kind" to a.kind, "amount" to a.amount, "saleId" to a.saleId, "purchaseId" to a.purchaseId,
                    "partyId" to a.partyId, "accountId" to a.accountId, "method" to a.method, "reference" to a.reference,
                    "note" to a.note, "paidAt" to a.paidAt, "createdAt" to a.createdAt, "createdBy" to a.createdBy, "reversalOf" to a.reversalOf
                )
            },
            "installmentPlans" to data.installmentPlans.map { a ->
                linkedMapOf<String, Any?>(
                    "id" to a.id, "saleId" to a.saleId, "partyId" to a.partyId, "downPayment" to a.downPayment, "financed" to a.financed,
                    "months" to a.months, "firstDueAt" to a.firstDueAt, "guarantorName" to a.guarantorName, "guarantorPhone" to a.guarantorPhone,
                    "cnic" to a.cnic, "note" to a.note, "createdAt" to a.createdAt
                )
            }
        )
        return Json.write(root)
    }

    /** Counts shown to the user before they confirm a restore. */
    fun summary(d: BackupData): String =
        "${d.products.size} phones, ${d.sales.size} sales, ${d.purchases.size} purchases, ${d.partners.size} partners, ${d.accounts.size} accounts, ${d.parties.size} customers/suppliers, ${d.payments.size} payments, ${d.saleReturns.size} returns, ${d.expenses.size} expenses, ${d.distributions.size} partner payouts, ${d.investors.size} capital partners, ${d.capitalEntries.size} capital entries" +
            (if (d.installmentPlans.isEmpty()) "" else ", ${d.installmentPlans.size} instalment plans")

    fun decode(text: String): BackupData {
        val parsed: Any? = try {
            Json.parse(text)
        } catch (e: JsonException) {
            throw BackupException("This is not a valid backup file (${e.message})")
        }
        val root = parsed as? Map<*, *> ?: throw BackupException("This is not a Mobile Shop Manager backup file")

        if (root["app"] != APP) throw BackupException("This is not a Mobile Shop Manager backup file")
        val version = (root["formatVersion"] as? Long) ?: throw BackupException("The backup file has no version")
        if (version > FORMAT_VERSION) throw BackupException("This backup was made by a newer version of the app - please update the app first")

        val products = list(root, "products").mapIndexed { i, o -> product(o, "phone #${i + 1}") }
        val sales = list(root, "sales").mapIndexed { i, o -> sale(o, "sale #${i + 1}") }
        val purchases = list(root, "purchases").mapIndexed { i, o -> purchase(o, "purchase #${i + 1}") }
        val partners = (root["partners"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "partner #${i + 1}")
            Partner(id = r.id(), name = r.text("name"), createdAt = r.long("createdAt"))
        }

        val accounts = (root["accounts"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "account #${i + 1}")
            Account(id = r.id(), name = r.text("name"), type = r.oneOf("type", "CASH", "BANK"), openingBalance = r.long("openingBalance"), createdAt = r.long("createdAt"))
        }
        val parties = (root["parties"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "customer/supplier #${i + 1}")
            Party(id = r.id(), kind = r.oneOf("kind", "CUSTOMER", "SUPPLIER"), name = r.text("name"), phone = r.text("phone"), openingBalance = r.long("openingBalance"), createdAt = r.long("createdAt"))
        }
        val payments = (root["payments"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "payment #${i + 1}")
            Payment(
                id = r.id(), kind = r.oneOf("kind", "RECEIPT", "PAYOUT", "REFUND"), amount = r.long("amount"),
                saleId = r.longOrNull("saleId"), purchaseId = r.longOrNull("purchaseId"), partyId = r.longOrNull("partyId"),
                accountId = r.long("accountId"), method = r.text("method"), reference = r.text("reference"), note = r.text("note"),
                paidAt = r.long("paidAt"), createdAt = r.long("createdAt"), createdBy = r.text("createdBy"), reversalOf = r.longOrNull("reversalOf")
            )
        }
        val saleReturns = (root["saleReturns"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "return #${i + 1}")
            SaleReturn(id = r.id(), saleId = r.long("saleId"), quantity = r.long("quantity").toInt(), refundAmount = r.long("refundAmount"), reason = r.text("reason"), returnedAt = r.long("returnedAt"), createdAt = r.long("createdAt"))
        }
        val expenses = (root["expenses"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "expense #${i + 1}")
            Expense(id = r.id(), category = r.text("category"), amount = r.long("amount"), accountId = r.long("accountId"), note = r.text("note"), spentAt = r.long("spentAt"), createdAt = r.long("createdAt"), voided = r.bool("voided"), voidedAt = r.longOrNull("voidedAt"))
        }
        val distributions = (root["distributions"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "partner payout #${i + 1}")
            Distribution(id = r.id(), partnerName = r.text("partnerName"), monthStart = r.long("monthStart"), amount = r.long("amount"), accountId = r.long("accountId"), paidAt = r.long("paidAt"), createdAt = r.long("createdAt"), voided = r.bool("voided"), voidedAt = r.longOrNull("voidedAt"))
        }
        val investors = (root["investors"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "partner #${i + 1}")
            Investor(id = r.id(), name = r.text("name"), phone = r.text("phone"), createdAt = r.long("createdAt"))
        }
        val capitalEntries = (root["capitalEntries"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "capital entry #${i + 1}")
            CapitalEntry(id = r.id(), investorId = r.long("investorId"), kind = r.oneOf("kind", "INVEST", "WITHDRAW"), amount = r.long("amount"), accountId = r.long("accountId"), effectiveAt = r.long("effectiveAt"), description = r.text("description"), createdAt = r.long("createdAt"), voided = r.bool("voided"), voidedAt = r.longOrNull("voidedAt"))
        }
        val investorPayouts = (root["investorPayouts"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "partner profit payout #${i + 1}")
            InvestorPayout(id = r.id(), investorId = r.long("investorId"), monthStart = r.long("monthStart"), amount = r.long("amount"), accountId = r.long("accountId"), paidAt = r.long("paidAt"), createdAt = r.long("createdAt"), voided = r.bool("voided"), voidedAt = r.longOrNull("voidedAt"))
        }
        val installmentPlans = (root["installmentPlans"] as? List<*> ?: emptyList<Any?>()).mapIndexed { i, o ->
            val r = Reader(o, "instalment plan #${i + 1}")
            InstallmentPlan(
                id = r.id(), saleId = r.long("saleId"), partyId = r.long("partyId"), downPayment = r.long("downPayment"), financed = r.long("financed"),
                months = r.int("months"), firstDueAt = r.long("firstDueAt"), guarantorName = r.text("guarantorName"), guarantorPhone = r.text("guarantorPhone"),
                cnic = r.text("cnic"), note = r.text("note"), createdAt = r.long("createdAt")
            ).also {
                r.nonNegative(it.downPayment, "downPayment")
                if (it.financed <= 0L) throw BackupException("The backup file has an instalment plan with nothing to pay")
                if (it.months !in 1..com.mobileshop.manager.domain.Installments.MAX_MONTHS) throw BackupException("The backup file has an instalment plan with a bad number of months")
            }
        }
        val shopProfile = (root["shopProfile"] as? Map<*, *>)?.let { m ->
            val r = Reader(m, "shop details")
            ShopProfile(id = 1, name = r.text("name"), owner = r.text("owner"), address = r.text("address"), phone = r.text("phone"), whatsapp = r.text("whatsapp"), ntn = r.text("ntn"), footer = r.text("footer"), logoFile = null)
        }
        requireUnique(investors.map { it.id }, "partner ids")
        requireUnique(investors.map { it.name.lowercase() }, "partner names")
        requireUnique(capitalEntries.map { it.id }, "capital entry ids")
        requireUnique(investorPayouts.map { it.id }, "partner payout ids")
        val investorIdSet = investors.map { it.id }.toSet()
        val acctIdSet = accounts.map { it.id }.toSet()
        for (c in capitalEntries) {
            if (c.investorId !in investorIdSet) throw BackupException("A capital entry points to a partner that is not in the backup")
            if (c.accountId !in acctIdSet) throw BackupException("A capital entry points to an account that is not in the backup")
            if (c.amount <= 0L) throw BackupException("A capital entry has an amount that is not above 0")
        }
        for (c in investorPayouts) {
            if (c.investorId !in investorIdSet) throw BackupException("A partner profit payout points to a partner that is not in the backup")
            if (c.accountId !in acctIdSet) throw BackupException("A partner profit payout points to an account that is not in the backup")
        }
        requireUnique(installmentPlans.map { it.id }, "instalment plan ids")
        requireUnique(installmentPlans.map { it.saleId }, "instalment plan sales")
        for (pl in installmentPlans) {
            if (pl.saleId !in sales.map { it.id }.toSet()) throw BackupException("An instalment plan points to a sale that is not in the backup")
            if (pl.partyId !in parties.map { it.id }.toSet()) throw BackupException("An instalment plan points to a customer that is not in the backup")
        }
        requireUnique(expenses.map { it.id }, "expense ids")
        requireUnique(distributions.map { it.id }, "payout ids")
        val acctIds = accounts.map { it.id }.toSet()
        for (x in expenses) if (x.accountId !in acctIds) throw BackupException("An expense points to an account that is not in the backup")
        for (x in distributions) if (x.accountId !in acctIds) throw BackupException("A partner payout points to an account that is not in the backup")
        requireUnique(saleReturns.map { it.id }, "return ids")
        for (r in saleReturns) if (r.saleId !in sales.map { it.id }.toSet()) throw BackupException("A return points to a sale that is not in the backup")
        requireUnique(accounts.map { it.id }, "account ids")
        requireUnique(accounts.map { it.name.lowercase() }, "account names")
        requireUnique(parties.map { it.id }, "customer/supplier ids")
        requireUnique(payments.map { it.id }, "payment ids")
        val accountIds = accounts.map { it.id }.toSet()
        val partyIds = parties.map { it.id }.toSet()
        val saleIds = sales.map { it.id }.toSet()
        val purchaseIds = purchases.map { it.id }.toSet()
        for (p in payments) {
            if (p.accountId !in accountIds) throw BackupException("A payment points to an account that is not in the backup")
            if (p.saleId != null && p.saleId !in saleIds) throw BackupException("A payment points to a sale that is not in the backup")
            if (p.purchaseId != null && p.purchaseId !in purchaseIds) throw BackupException("A payment points to a purchase that is not in the backup")
            if (p.partyId != null && p.partyId !in partyIds) throw BackupException("A payment points to a customer/supplier that is not in the backup")
        }
        for (s in sales) if (s.partyId != null && s.partyId !in partyIds) throw BackupException("A sale points to a customer that is not in the backup")
        for (p in purchases) if (p.partyId != null && p.partyId !in partyIds) throw BackupException("A purchase points to a supplier that is not in the backup")

        requireUnique(products.map { it.id }, "phone ids")
        requireUnique(sales.map { it.id }, "sale ids")
        requireUnique(purchases.map { it.id }, "purchase ids")
        requireUnique(partners.map { it.id }, "partner ids")
        requireUnique(partners.map { it.name.lowercase() }, "partner names")
        val imeis = products.flatMap { listOfNotNull(it.imei1, it.imei2) }
        requireUnique(imeis, "IMEI numbers")
        val data = BackupData(products, sales, purchases, partners, accounts, parties, payments, saleReturns, expenses, distributions, shopProfile, investors, capitalEntries, investorPayouts, installmentPlans)
        return if (version < 2L) upgradeV1(data) else data
    }

    /**
     * A version-1 backup has no payment records. Same rule as the database upgrade: a Cash account
     * is created, money received on non-cancelled sales becomes receipts, and purchases are assumed
     * paid in full in cash.
     */
    internal fun upgradeV1(d: BackupData): BackupData {
        val cash = Account(id = 1L, name = "Cash", type = "CASH", openingBalance = 0L, createdAt = 0L)
        val walkIn = "walk-in customer"
        val parties = mutableListOf<Party>()
        fun party(kind: String, name: String, phone: String): Long {
            val n = name.trim().ifEmpty { "Walk-in customer" }
            val ph = phone.trim()
            val hit = parties.firstOrNull { it.kind == kind && it.name.equals(n, ignoreCase = true) && it.phone == ph }
            if (hit != null) return hit.id
            val id = parties.size + 1L
            parties += Party(id = id, kind = kind, name = n, phone = ph, openingBalance = 0L, createdAt = 0L)
            return id
        }
        var nextId = 1L
        val pays = mutableListOf<Payment>()
        val sales = d.sales.map { s ->
            val paid = if (s.voided) 0L else s.amountPaid
            val named = s.customerName.trim().lowercase().let { it.isNotEmpty() && it != walkIn }
            val owes = !s.voided && s.unitPrice * s.quantity > paid
            val pid = if (named || owes) party("CUSTOMER", s.customerName, s.customerPhone) else null
            if (paid > 0L) pays += Payment(id = nextId++, kind = "RECEIPT", amount = paid, saleId = s.id, partyId = pid, accountId = 1L, note = "Carried over from earlier version", paidAt = s.soldAt, createdAt = s.createdAt)
            s.copy(amountPaid = paid, partyId = pid)
        }
        val purchases = d.purchases.map { p ->
            val paid = p.unitCost * p.quantity
            val pid = if (p.supplierName.isNotBlank()) party("SUPPLIER", p.supplierName, p.supplierPhone) else null
            if (paid > 0L) pays += Payment(id = nextId++, kind = "PAYOUT", amount = paid, purchaseId = p.id, partyId = pid, accountId = 1L, note = "Assumed paid in cash (earlier version)", paidAt = p.purchasedAt, createdAt = p.createdAt)
            p.copy(amountPaid = paid, partyId = pid)
        }
        return d.copy(sales = sales, purchases = purchases, accounts = listOf(cash), parties = parties, payments = pays)
    }

    private fun list(root: Map<*, *>, key: String): List<Any?> =
        root[key] as? List<Any?> ?: throw BackupException("The backup file is missing the '$key' list")

    private fun requireUnique(values: List<Any>, what: String) {
        if (values.toSet().size != values.size) throw BackupException("The backup file has repeated $what")
    }

    private fun product(o: Any?, where: String): Product {
        val r = Reader(o, where)
        val p = Product(
            id = r.id(), brand = r.text("brand"), model = r.text("model"),
            ramGb = r.int("ramGb"), storageGb = r.int("storageGb"), colour = r.text("colour"),
            imei1 = r.imei("imei1"), imei2 = r.imei("imei2"),
            purchasePrice = r.long("purchasePrice"), sellingPrice = r.long("sellingPrice"), quantity = r.int("quantity"),
            createdAt = r.long("createdAt"), updatedAt = r.long("updatedAt"),
            partnerName = r.textOrNull("partnerName"), partnerCapital = r.longOr("partnerCapital", 0), partnerSharePct = r.pct("partnerSharePct")
        )
        r.nonNegative(p.purchasePrice, "purchasePrice"); r.nonNegative(p.sellingPrice, "sellingPrice")
        r.nonNegative(p.quantity.toLong(), "quantity"); r.nonNegative(p.partnerCapital, "partnerCapital")
        return p
    }

    private fun sale(o: Any?, where: String): Sale {
        val r = Reader(o, where)
        val s = Sale(
            id = r.id(), productId = r.longOrNull("productId"), itemLabel = r.text("itemLabel"),
            imei1 = r.imei("imei1"), imei2 = r.imei("imei2"),
            customerName = r.text("customerName"), customerPhone = r.text("customerPhone"),
            quantity = r.int("quantity"), unitCost = r.long("unitCost"), unitPrice = r.long("unitPrice"),
            amountPaid = r.long("amountPaid"), soldAt = r.long("soldAt"), note = r.text("note"),
            voided = r.bool("voided"), voidedAt = r.longOrNull("voidedAt"), createdAt = r.long("createdAt"),
            partnerName = r.textOrNull("partnerName"), partnerCapital = r.longOr("partnerCapital", 0), partnerSharePct = r.pct("partnerSharePct"),
            partyId = r.longOrNull("partyId"), returnedQty = r.longOr("returnedQty", 0).toInt(), invoiceId = r.longOrNull("invoiceId")
        )
        if (s.returnedQty < 0 || s.returnedQty > s.quantity) throw BackupException("The backup file has a bad returned quantity on a sale")
        r.nonNegative(s.unitCost, "unitCost"); r.nonNegative(s.unitPrice, "unitPrice")
        r.nonNegative(s.amountPaid, "amountPaid"); r.nonNegative(s.quantity.toLong(), "quantity")
        return s
    }

    private fun purchase(o: Any?, where: String): Purchase {
        val r = Reader(o, where)
        val p = Purchase(
            id = r.id(), productId = r.longOrNull("productId"), itemLabel = r.text("itemLabel"),
            imei1 = r.imei("imei1"), imei2 = r.imei("imei2"),
            supplierName = r.text("supplierName"), supplierPhone = r.text("supplierPhone"),
            quantity = r.int("quantity"), unitCost = r.long("unitCost"), purchasedAt = r.long("purchasedAt"),
            note = r.text("note"), createdAt = r.long("createdAt"),
            partnerName = r.textOrNull("partnerName"), partnerCapital = r.longOr("partnerCapital", 0), partnerSharePct = r.pct("partnerSharePct"),
            partyId = r.longOrNull("partyId"), amountPaid = r.longOr("amountPaid", 0),
            voided = r.boolOr("voided", false), voidedAt = r.longOrNull("voidedAt")
        )
        r.nonNegative(p.unitCost, "unitCost"); r.nonNegative(p.quantity.toLong(), "quantity"); r.nonNegative(p.amountPaid, "amountPaid")
        return p
    }

    /** Typed access to one JSON record with readable error messages. */
    private class Reader(o: Any?, private val where: String) {
        private val m: Map<*, *> = o as? Map<*, *> ?: throw BackupException("The backup file has a damaged record ($where)")
        private fun bad(field: String): Nothing = throw BackupException("The backup file has a bad '$field' value in $where")

        fun id(): Long = long("id").also { if (it <= 0L) bad("id") }
        fun long(f: String): Long = m[f] as? Long ?: bad(f)
        fun longOrNull(f: String): Long? = if (m[f] == null) null else (m[f] as? Long ?: bad(f))
        fun longOr(f: String, d: Long): Long = if (m[f] == null) d else (m[f] as? Long ?: bad(f))
        fun int(f: String): Int = long(f).let { if (it < Int.MIN_VALUE || it > Int.MAX_VALUE) bad(f) else it.toInt() }
        fun boolOr(f: String, d: Boolean): Boolean = if (m[f] == null) d else (m[f] as? Boolean ?: bad(f))
        fun bool(f: String): Boolean = m[f] as? Boolean ?: bad(f)
        fun text(f: String): String = m[f] as? String ?: bad(f)
        fun textOrNull(f: String): String? = if (m[f] == null) null else (m[f] as? String ?: bad(f))
        fun pct(f: String): Int = longOr(f, 0).let { if (it !in 0..99) bad(f) else it.toInt() }
        fun imei(f: String): String? {
            val v = textOrNull(f) ?: return null
            if (v.length != 15 || !v.all { it in '0'..'9' }) bad(f)
            return v
        }
        fun oneOf(f: String, vararg allowed: String): String = text(f).also { if (it !in allowed) bad(f) }
        fun nonNegative(v: Long, f: String) { if (v < 0L) bad(f) }
    }
}
