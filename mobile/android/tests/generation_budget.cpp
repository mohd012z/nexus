#include "generation_budget.hpp"
#include <cassert>
#include <iostream>
int main(){
    assert(msa::generation_budget(600,4096,0)==3495);
    assert(msa::generation_budget(600,4096,16)==16);
    assert(msa::generation_budget(4090,4096,0)==5);
    assert(msa::generation_budget(4095,4096,0)==0);
    assert(msa::generation_budget(4096,4096,0)==0);
    assert(msa::generation_budget(0,4096,0)==0);
    assert(msa::generation_budget(1,0,0)==0);
    assert(msa::generation_budget(4090,4096,16)==5);
    assert(msa::generation_budget(600,4096,-1)==0);
    std::cout<<"9 generation budget cases PASS\n";
}
