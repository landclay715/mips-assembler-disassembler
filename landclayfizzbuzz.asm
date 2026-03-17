.data 
FIZZ: .asciiz "FIZZ"      
BUZZ: .asciiz "BUZZ"
FIZZBUZZ: .asciiz "FIZZBUZZ"

newline: .asciiz "/n"

.text 

li $t0, 0 
li $t1, 100
li $t2, 0 # t2 - iterator (i)
li $t3, 0 # t3 is our sum 
loop:
addi $t2, $t2, 1
li $v0, 1
move $a0, $t2
syscall
#print a new line 
li $v0, 11
li $a0, 10
syscall 
bne $t2, $t1, loop
 
main:       
jal PrintFizz
jal PrintBuzz
jal PrintFizzBuzz


j End
   
   
   
PrintFizz:
    li $v0, 4
    la $a0, FIZZ	
    syscall
jr $ra 

PrintBuzz:
    li $v0, 4
    la $a0, BUZZ	
    syscall
jr $ra 

PrintFizzBuzz:
    li $v0, 4
    la $a0, FIZZBUZZ	
    syscall
jr $ra 

End: