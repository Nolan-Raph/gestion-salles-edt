// =====================================================
// dashboard.js — Version refonte UI FST Settat
// =====================================================

/**
 * Visibilité des champs selon le rôle sélectionné (modale)
 */
function checkRoleVisibility(roleValue) {
    ['etudiantFields','responsableFields','enseignantFields','technicienFields'].forEach(id => {
        const el = document.getElementById(id);
        if (el) el.style.display = 'none';
    });
    const map = {
        'ROLE_RESPONSABLE_PEDAGOGIQUE': 'responsableFields',
        'ROLE_ENSEIGNANT':              'enseignantFields',
        'ROLE_TECHNICIEN':              'technicienFields',
        'ROLE_ETUDIANT':                'etudiantFields'
    };
    if (map[roleValue]) document.getElementById(map[roleValue]).style.display = 'block';

    // Afficher/cacher les filtres académiques dans la barre de filtre
    const isEtu = (roleValue === 'ROLE_ETUDIANT');
    const filtreAcademic = document.getElementById('filtreAcademic');
    if (filtreAcademic) filtreAcademic.style.display = isEtu ? 'flex' : 'none';
}

/**
 * Cascade filière → niveau dans la modale utilisateur
 */
function chargerNiveaux(filiereId) {
    const sel = document.getElementById('niveauSelect');
    const selG = document.getElementById('groupeSelect');
    if (!sel) return;
    sel.innerHTML = '<option value="">Choisir un niveau</option>';
    if (selG) selG.innerHTML = '<option value="">À affecter plus tard</option>';
    if (!filiereId) return;
    fetch('/admin/api/niveaux-par-filiere?filiereId=' + filiereId)
        .then(r => r.json())
        .then(ns => ns.forEach(n => sel.appendChild(new Option(n.intitule, n.id))))
        .catch(e => console.error('Erreur niveaux:', e));
}

/**
 * Cascade niveau → groupes dans la modale
 */
function chargerGroupes(niveauId) {
    const sel = document.getElementById('groupeSelect');
    if (!sel) return;
    sel.innerHTML = '<option value="">À affecter plus tard</option>';
    if (!niveauId) return;
    fetch('/admin/api/groupes-par-niveau?niveauId=' + niveauId)
        .then(r => r.json())
        .then(gs => gs.forEach(g => sel.appendChild(new Option(g.nom, g.id))))
        .catch(e => console.warn('Groupes non disponibles:', e));
}

/**
 * Cascade filière → niveaux dans la barre de FILTRE du tableau
 */
function chargerNiveauxFiltre(filiereId) {
    const sel = document.getElementById('selectNiveau');
    if (!sel) return;
    sel.innerHTML = '<option value="">Tous niveaux</option>';
    if (!filiereId) { appliquerFiltres(); return; }
    fetch('/admin/api/niveaux-par-filiere?filiereId=' + filiereId)
        .then(r => r.json())
        .then(ns => {
            ns.forEach(n => sel.appendChild(new Option(n.intitule, n.id)));
            // Refresh Select2 si initialisé
            if (typeof $ !== 'undefined' && $.fn.select2) $('#selectNiveau').trigger('change.select2');
            appliquerFiltres();
        });
}

/**
 * Filtre le tableau utilisateurs via l'API
 */
function appliquerFiltres() {
    const role      = (document.getElementById('filtreRole')  || {}).value || 'TOUS';
    const recherche = (document.getElementById('rechercheNom')|| {}).value || '';
    const filiereId = (document.getElementById('selectFiliere')|| {}).value || '';
    const niveauId  = (document.getElementById('selectNiveau') || {}).value || '';

    // Affichage conditionnel filtres académiques
    const isEtu = (role === 'ROLE_ETUDIANT');
    const filtreAcademic = document.getElementById('filtreAcademic');
    if (filtreAcademic) filtreAcademic.style.display = isEtu ? 'flex' : 'none';

    let url = '/admin/api/utilisateurs/filtrer?role=' + role + '&recherche=' + encodeURIComponent(recherche);
    if (isEtu) {
        if (filiereId) url += '&filiereId=' + filiereId;
        if (niveauId)  url += '&niveauId='  + niveauId;
    }

    const tbody = document.getElementById('tableUtilisateurs');
    if (!tbody) return;

    fetch(url)
        .then(res => res.json())
        .then(data => {
            if (!data.length) {
                tbody.innerHTML = `<tr><td colspan="4" class="text-center py-4" style="color:var(--fst-muted);font-size:13.5px">
                    <i class="bi bi-inbox me-2"></i>Aucun utilisateur trouvé</td></tr>`;
                return;
            }

            const roleLabels = {
                'ROLE_ADMIN':                   { label:'Admin',        cls:'fst-badge-red' },
                'ROLE_RESPONSABLE_PEDAGOGIQUE': { label:'Resp. Péd.',   cls:'fst-badge-navy' },
                'ROLE_ENSEIGNANT':              { label:'Enseignant',   cls:'fst-badge-green' },
                'ROLE_ETUDIANT':                { label:'Étudiant',     cls:'fst-badge-blue' },
                'ROLE_TECHNICIEN':              { label:'Technicien',   cls:'fst-badge-amber' }
            };

            tbody.innerHTML = data.map(u => {
                const rolesBadges = (u.roles || []).map(r => {
                    const info = roleLabels[r] || { label: r.replace('ROLE_',''), cls:'fst-badge-navy' };
                    return `<span class="fst-badge ${info.cls}">${info.label}</span>`;
                }).join(' ');

                return `<tr>
                    <td>
                        <div style="display:flex;align-items:center;gap:10px">
                            <div style="width:32px;height:32px;background:var(--fst-blue-lt);color:var(--fst-blue);
                                        border-radius:8px;display:flex;align-items:center;justify-content:center;
                                        font-size:11px;font-weight:700;flex-shrink:0">
                                ${(u.prenom||'?')[0]}${(u.nom||'?')[0]}
                            </div>
                            <div>
                                <div style="font-weight:600;font-size:13.5px">${u.nom} ${u.prenom}</div>
                            </div>
                        </div>
                    </td>
                    <td style="color:var(--fst-muted);font-size:13px">${u.username}</td>
                    <td>${rolesBadges}</td>
                    <td style="text-align:right">
                        <div style="display:flex;gap:6px;justify-content:flex-end">
                            <button class="fst-btn fst-btn-outline fst-btn-sm"
                                    onclick="preparerModification(${u.id})">
                                <i class="bi bi-pencil"></i>
                            </button>
                            <a href="/admin/utilisateurs/delete/${u.id}"
                               class="fst-btn fst-btn-danger fst-btn-sm"
                               onclick="return confirm('Supprimer cet utilisateur ?')">
                                <i class="bi bi-trash"></i>
                            </a>
                        </div>
                    </td>
                </tr>`;
            }).join('');
        })
        .catch(err => {
            console.error('Erreur filtrage:', err);
            tbody.innerHTML = `<tr><td colspan="4" class="text-center py-4 text-danger">
                <i class="bi bi-exclamation-triangle me-2"></i>Erreur de chargement</td></tr>`;
        });
}

function togglePass() {
    const f = document.getElementById('passField');
    if (f) f.type = (f.type === 'password') ? 'text' : 'password';
}

/**
 * Modale ajout utilisateur
 */
function preparerAjout() {
    const form = document.querySelector('#userModal form');
    if (form) form.reset();
    ['etudiantFields','responsableFields','enseignantFields','technicienFields'].forEach(id => {
        const el = document.getElementById(id);
        if (el) el.style.display = 'none';
    });
    const inputId = document.getElementById('userId');
    if (inputId) inputId.value = '';
    const title = document.getElementById('modalTitle');
    if (title) title.textContent = 'Ajouter un utilisateur';
    new bootstrap.Modal(document.getElementById('userModal')).show();
}

/**
 * Modale modification utilisateur
 */
function preparerModification(userId) {
    const inputId = document.getElementById('userId');
    if (inputId) inputId.value = userId;

    fetch('/admin/utilisateurs/get/' + userId)
        .then(r => { if (!r.ok) throw new Error('Introuvable'); return r.json(); })
        .then(user => {
            const form = document.querySelector('#userModal form');
            const f = (name) => form.querySelector('[name="' + name + '"]');

            if (f('nom'))      f('nom').value      = user.nom      || '';
            if (f('prenom'))   f('prenom').value   = user.prenom   || '';
            if (f('username')) f('username').value = user.username || '';

            const roles = user.roles || [];
            const roleSelect = form.querySelector('select[name="rolesSelectionnes"]');
            if (roleSelect && roles.length > 0) {
                roleSelect.value = roles[0];
                checkRoleVisibility(roles[0]);
            }
            if (roles.includes('ROLE_TECHNICIEN') || roles.includes('ROLE_RESPONSABLE_PEDAGOGIQUE')) {
                const tel = f('telephone');
                if (tel && user.telephone) tel.value = user.telephone;
            }
            if (roles.includes('ROLE_ENSEIGNANT')) {
                const spec = f('specialite');
                if (spec && user.specialite) spec.value = user.specialite;
            }
            document.getElementById('modalTitle').textContent = 'Modifier l\'utilisateur';
            new bootstrap.Modal(document.getElementById('userModal')).show();
        })
        .catch(err => {
            console.error('Erreur chargement utilisateur:', err);
            alert('Impossible de charger les données.');
        });
}

function updateEffectif(niveauId) {
    if (!niveauId) return;
    fetch('/admin/api/effectif-niveau?niveauId=' + niveauId)
        .then(r => r.json())
        .then(count => { const d = document.getElementById('countDisplay'); if (d) d.innerText = count; });
}