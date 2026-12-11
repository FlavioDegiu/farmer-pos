
package com.farmerpos.app.printing

import com.farmerpos.app.printing.encoding.EscPosEncoder

object TestReceipt {

    fun build(): ByteArray {

        return EscPosEncoder()
            .initialize()
            .alignCenter()
            .bold(true)
            .line("RESTAURANT POS")
            .bold(false)
            .line("PRECONTO NON FISCALE")
            .feed()
            .alignLeft()
            .line("Tavolo: 05")
            .line("--------------------------------")
            .line("QTA  ARTICOLO       P.UNIT  TOT.")
            .line("  2  Carbonara       12,00 24,00")
            .line("  1  Tagliata        18,00 18,00")
            .line("  1  Acqua            2,50  2,50")
            .line("  2  Coperto          2,00  4,00")
            .line("--------------------------------")
            .bold(true)
            .line("TOTALE                 48,50 EUR")
            .bold(false)
            .feed()
            .alignCenter()
            .line("Grazie e arrivederci!")
            .feed(4)
            .cut()
            .build()
    }
}
