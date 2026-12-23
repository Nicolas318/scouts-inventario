package com.example.inventariotiendas

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.inventariotiendas.databinding.ItemTiendaBinding
import java.text.SimpleDateFormat
import java.util.Locale

class TiendaAdapter(
    private val onClick: (Tienda) -> Unit
) : ListAdapter<Tienda, TiendaAdapter.ViewHolder>(Diferencias) {

    inner class ViewHolder(private val binding: ItemTiendaBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(tienda: Tienda) {
            val ctx = binding.root.context
            val res = ctx.resources
            binding.tvNombre.text = tienda.nombre_tienda
            binding.ivTipo.setImageResource(
                if (tienda.tipo_tienda == "Iglú") R.drawable.ic_iglu else R.drawable.ic_canadiense
            )
            binding.tvDatos.text = listOf(
                tienda.tipo_tienda,
                res.getQuantityString(R.plurals.piquetas, tienda.num_piquetas, tienda.num_piquetas),
                res.getQuantityString(R.plurals.gomas, tienda.num_gomas, tienda.num_gomas)
            ).joinToString(", ")
            binding.tvFecha.text = tienda.fecha_revision
                ?.let { "Revisada el " + SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(it.toDate()) }
                ?: "Sin fecha de revisión"

            val reparaciones = tienda.reparaciones.orEmpty()
            val mostrar = tienda.estado == REPARAR && reparaciones.isNotEmpty()
            binding.tvReparaciones.visibility = if (mostrar) View.VISIBLE else View.GONE
            binding.tvReparaciones.text =
                "Falta reparar: " + reparaciones.joinToString(", ") { it.lowercase(Locale.getDefault()) }

            val (fondo, texto) = when (tienda.estado) {
                "Usada" -> R.color.usada_fondo to R.color.usada_texto
                REPARAR -> R.color.reparar_fondo to R.color.reparar_texto
                else -> R.color.nueva_fondo to R.color.nueva_texto
            }
            binding.tvEstado.text = tienda.estado
            binding.tvEstado.setTextColor(ContextCompat.getColor(ctx, texto))
            binding.tvEstado.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, fondo))

            binding.root.setOnClickListener { onClick(tienda) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemTiendaBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    private object Diferencias : DiffUtil.ItemCallback<Tienda>() {
        override fun areItemsTheSame(a: Tienda, b: Tienda) = a.id == b.id
        override fun areContentsTheSame(a: Tienda, b: Tienda) = a == b
    }
}
