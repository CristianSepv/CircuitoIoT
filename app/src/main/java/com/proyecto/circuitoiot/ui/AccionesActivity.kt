package com.proyecto.circuitoiot.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import com.proyecto.circuitoiot.data.Accion
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.databinding.ActivityAccionesBinding
import com.proyecto.circuitoiot.databinding.ItemAccionBinding

class AccionesActivity : BaseActivity() {

    private lateinit var b: ActivityAccionesBinding
    private val adapter = AccionesAdapter()
    private var consulta: Query? = null
    private var listener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!haySesion()) return
        b = ActivityAccionesBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.tvNombre.text = nombreActual
        b.rvAcciones.layoutManager = LinearLayoutManager(this)
        b.rvAcciones.adapter = adapter
        b.btnVolver.setOnClickListener { finish() }

        // Últimas 50 acciones, las más nuevas primero
        consulta = Fb.acciones.orderByChild("timestamp").limitToLast(50)
        listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val lista = s.children.mapNotNull { it.getValue(Accion::class.java) }.reversed()
                adapter.actualizar(lista)
                b.tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
                b.tvVacio.text = "No hay acciones registradas"
            }
            override fun onCancelled(e: DatabaseError) = toast("Error: ${e.message}")
        }
        Fb.asegurarAuth({ consulta!!.addValueEventListener(listener!!) }, { toast(it) })
    }

    override fun onDestroy() {
        listener?.let { consulta?.removeEventListener(it) }
        super.onDestroy()
    }
}

// Adaptador de la lista de acciones
class AccionesAdapter : RecyclerView.Adapter<AccionesAdapter.VH>() {

    private var datos: List<Accion> = emptyList()

    fun actualizar(nuevos: List<Accion>) {
        datos = nuevos
        notifyDataSetChanged()
    }

    class VH(val b: ItemAccionBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemAccionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = datos.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val a = datos[pos]
        h.b.tvFecha.text = "Fecha     : ${a.fecha}"
        h.b.tvHora.text = "Hora      : ${a.hora}"
        h.b.tvUsuario.text = "Usuario   : ${a.usuario}"
        h.b.tvAccion.text = "Acción    : ${a.accion}"
        h.b.tvDistancia.text = "Distancia : ${if (a.distancia >= 0) "${a.distancia} cm" else "-"}"
    }
}
