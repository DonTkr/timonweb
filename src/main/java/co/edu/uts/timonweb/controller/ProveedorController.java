package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.ProveedorForm;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * CRUD de proveedores (SDD-08): Jefe de Compras y Administrador.
 * Inactivar saca al proveedor de las nuevas órdenes de compra pero conserva su historial.
 */
@Controller
@RequestMapping("/compras/proveedores")
public class ProveedorController {

    private final ProveedorRepository proveedores;

    public ProveedorController(ProveedorRepository proveedores) {
        this.proveedores = proveedores;
    }

    @GetMapping
    public String listar(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "activos") String estado,
                         Model model) {
        model.addAttribute("lista", proveedores.buscar(Filtros.texto(q), Filtros.estado(estado)));
        model.addAttribute("q", q);
        model.addAttribute("estado", estado);
        return "compras/proveedores";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("proveedor", new ProveedorForm());
        return "compras/proveedor-form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("proveedor", ProveedorForm.desde(buscar(id)));
        return "compras/proveedor-form";
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("proveedor") ProveedorForm form, BindingResult errores,
                          RedirectAttributes aviso) {
        if (errores.hasErrors()) {
            return "compras/proveedor-form";
        }
        Proveedor p = form.isNuevo() ? new Proveedor() : buscar(form.getIdProveedor());
        form.copiarA(p);
        proveedores.save(p);
        aviso.addFlashAttribute("aviso", (form.isNuevo() ? "Proveedor creado: " : "Cambios guardados: ") + p.getNombre());
        return "redirect:/compras/proveedores";
    }

    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, RedirectAttributes aviso) {
        Proveedor p = buscar(id);
        p.setActivo(false);
        proveedores.save(p);
        aviso.addFlashAttribute("aviso", "Proveedor inactivado: " + p.getNombre()
                + ". No aparecerá en nuevas órdenes de compra; su historial se conserva.");
        return "redirect:/compras/proveedores";
    }

    @PostMapping("/{id}/activar")
    public String activar(@PathVariable Long id, RedirectAttributes aviso) {
        Proveedor p = buscar(id);
        p.setActivo(true);
        proveedores.save(p);
        aviso.addFlashAttribute("aviso", "Proveedor activado: " + p.getNombre());
        return "redirect:/compras/proveedores";
    }

    private Proveedor buscar(Long id) {
        return proveedores.findById(id).orElseThrow(() -> Filtros.noEncontrado("El proveedor"));
    }
}
