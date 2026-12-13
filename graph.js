/* Bounded, local-only DAG execution. Imported external workflow nodes never execute. */
(function(root){'use strict';
const core=typeof module!=='undefined'&&module.exports?require('./core'):root.Nexus;
const kinds=Object.freeze({calculator:'/calc ',knowledge:'/search ',planner:'/plan ',business:'/invoice '});
const validId=s=>typeof s==='string'&&/^[a-zA-Z0-9_-]{1,40}$/.test(s);
function validate(g){if(!g||g.format!=='nexus.dag.v1'||!Array.isArray(g.nodes)||g.nodes.length<1||g.nodes.length>24)throw Error('Workflow must have 1–24 nodes.');const ids=new Set();for(const n of g.nodes){if(!n||!validId(n.id)||ids.has(n.id)||!Object.hasOwn(kinds,n.skill)||typeof n.input!=='string'||n.input.length>3900||!Array.isArray(n.deps)||n.deps.length>8||new Set(n.deps).size!==n.deps.length)throw Error('Invalid or duplicate node.');ids.add(n.id);}for(const n of g.nodes)for(const d of n.deps)if(!ids.has(d))throw Error('Missing dependency: '+d);const pending=[...g.nodes],order=[],done=new Set();while(pending.length){const i=pending.findIndex(n=>n.deps.every(d=>done.has(d)));if(i<0)throw Error('Dependency cycle.');const n=pending.splice(i,1)[0];done.add(n.id);order.push({id:n.id,skill:n.skill,input:n.input,deps:[...n.deps]});}return order;}
// Checkpoints are local, unencrypted cache records for deterministic skills only.
async function fingerprint(g,docs){
 const graph=validate(g);const snapshot=docs.slice(0,50).map(d=>({name:String(d.name),text:typeof d.text==='string'?d.text.slice(0,200000):null}));
 if(!globalThis.crypto?.subtle)throw Error('Secure SHA-256 unavailable in this browser. Checkpoint disabled.');
 const bytes=new TextEncoder().encode(JSON.stringify(['nexus.checkpoint.v1',graph,snapshot]));
 const hash=await crypto.subtle.digest('SHA-256',bytes);
 return Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('');
}
function restore(g,checkpoint,key){
 if(!checkpoint||checkpoint.format!=='nexus.checkpoint.v1'||checkpoint.key!==key||!checkpoint.done||typeof checkpoint.done!=='object'||Array.isArray(checkpoint.done))throw Error('Checkpoint does not match current graph or documents. Start a new run.');
 const out=Object.create(null),order=validate(g),ids=new Set(order.map(n=>n.id));
 for(const id of Object.keys(checkpoint.done))if(!ids.has(id))throw Error('Checkpoint contains unknown node.');
 for(const n of order){if(!Object.hasOwn(checkpoint.done,n.id))continue;const r=checkpoint.done[n.id];if(!r||r.state!=='done'||typeof r.text!=='string'||r.text.length>16000||!Array.isArray(r.sources)||r.sources.length>3||r.sources.some(x=>typeof x!=='string'||x.length>1000)||n.deps.some(d=>!Object.hasOwn(out,d)))throw Error('Invalid checkpoint or incomplete dependencies.');out[n.id]={state:'done',text:r.text,sources:[...r.sources]};}
 return out;
}
function checkpoint(g,key,results){const done=Object.create(null);for(const n of validate(g)){if(results[n.id]?.state==='done')done[n.id]=results[n.id];}return {format:'nexus.checkpoint.v1',key,done,updated:new Date().toISOString()};}
async function run(g,docs=[],opts={}){const order=validate(g),results=Object.create(null),start=Date.now(),limit=Math.max(100,Math.min(30000,opts.timeoutMs||15000));const emit=()=>opts.onUpdate?.(JSON.parse(JSON.stringify(results)));for(const n of order){results[n.id]=opts.restored&&Object.hasOwn(opts.restored,n.id)?opts.restored[n.id]:{state:'pending'};}emit();for(const n of order){if(results[n.id].state==='done')continue;await new Promise(r=>setTimeout(r,0));let out=results[n.id];if(opts.signal?.aborted){out.state='cancelled';emit();continue;}if(Date.now()-start>=limit){out.state='timed_out';emit();continue;}if(n.deps.some(d=>results[d].state!=='done')){out.state='blocked';emit();continue;}out.state='running';emit();try{let q=n.input.replace(/\$\{([a-zA-Z0-9_-]+)\}/g,(_,id)=>{if(!n.deps.includes(id))throw Error('Reference must be a direct dependency: '+id);return results[id].text;});if(!q.trim()||q.length>3900)throw Error('Input empty or too large.');let r=core.route(kinds[n.skill]+q,docs);if(n.skill==='calculator'){r={...r,text:String(core.calculate(q))};}if(n.skill==='business'&&!r.text.startsWith('SIMULASI SAHAJA'))throw Error(r.text);out.state='done';out.text=r.text;out.sources=r.sources||[];}catch(e){out.state='failed';out.error=String(e.message).slice(0,300);}emit();}return results;}
function agent(a){if(!a||!validId(a.id)||typeof a.name!=='string'||!a.name.trim()||a.name.length>60||!Object.hasOwn(kinds,a.skill)||typeof a.input!=='string'||a.input.length>3900)throw Error('Invalid agent configuration.');return {id:a.id,name:a.name.trim(),skill:a.skill,input:a.input};}
const api={validate,run,agent,kinds,fingerprint,restore,checkpoint};if(typeof module!=='undefined'&&module.exports)module.exports=api;else root.NexusGraph=api;
})(globalThis);
